package com.loreapp.loreapp.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * ALGORITME DEL WRAPPED: decideix QUINES FOTOS s'ensenyen.
 *
 * ================================  LA IDEA, EN PARAULES  ================================
 *
 * A cada foto li posem una PUNTUACIÓ que és la suma de tres coses:
 *
 *   1. CORS       -> els cors que ha rebut la foto.
 *   2. COMENTARIS -> els comentaris de la foto i els de l'EVENT al qual pertany.
 *   3. PRESÈNCIA  -> la gent que hi apareix.
 *
 * Després, si l'event de la foto estava PROGRAMAT, la nota final es multiplica per 1,10.
 * Finalment ordenem les fotos de més a menys nota i triem les de dalt, sense passar-nos d'un
 * màxim de fotos per event (perquè no siguen totes de la mateixa nit).
 *
 * La regla que es repeteix: "el que fa una persona val menys com més vegades ho fa" (pes = 1/√N).
 * Però la N no es compta igual en les tres parts:
 *
 *   - CORS:       N = tots els cors que la persona ha donat en TOT L'ANY.
 *                 (Qui dona cors a tot diferencia poc; qui en dona pocs, cada cor seu val més.)
 *   - PRESÈNCIA:  N = els EVENTS on la persona apareix en tot l'any.
 *   - COMENTARIS: N = els comentaris vàlids de la persona A ESTA FOTO (màxim 3). No hi ha comptador
 *                 de l'any: només importa quant parla de la foto, no quant escriu en total.
 *
 * Una foto NO necessita cap cor ni cap comentari per poder eixir.
 *
 * Aquesta classe NO toca la base de dades ni res de fora: rep fotos i en torna unes quantes.
 * Per això es pot provar fàcilment (mira WrappedAlgorithmServiceTest).
 * Qui la fa servir és WrappedService.topPhotos, que carrega les dades i les hi passa.
 */
@Service
public class WrappedAlgorithmService {

    // =====================================================================================
    // 1. LES DADES QUE REP L'ALGORITME
    // =====================================================================================

    /**
     * Els cors que UNA persona ha donat a UNA foto.
     *
     * @param userId qui els ha donat
     * @param hearts quants: 1 (m'agrada) o 2 (m'encanta)
     */
    public record HeartGiven(long userId, int hearts) {}

    /**
     * Una foto candidata a eixir al Wrapped.
     *
     * @param id               identificador de la foto
     * @param eventId          de quin event és (serveix per comptar events, per heretar els comentaris
     *                         de l'event i per no triar massa fotos del mateix)
     * @param hearts           els cors que ha rebut, un element per persona que n'ha donat
     * @param commentAuthorIds qui ha escrit cada comentari D'ESTA FOTO: UN element per comentari
     *                         (si Pau n'ha escrit 2, el seu id apareix 2 vegades)
     * @param peopleIds        les persones que "apareixen" a la foto. De moment l'app no etiqueta ningú,
     *                         així que qui cride a l'algoritme hi passa els participants de l'event.
     *                         Quan hi haja etiquetes, només caldrà passar-hi les etiquetes.
     * @param plannedEvent     true si l'event d'esta foto estava PROGRAMAT, és a dir, es va crear abans del seu dia.
     *                         Es calcula amb PlanReminderService.wasPlan(createdAt, eventDate).
     */
    public record Photo(long id, long eventId, List<HeartGiven> hearts,
                        List<Long> commentAuthorIds, List<Long> peopleIds, boolean plannedEvent) {}

    // =====================================================================================
    // 2. ELS PARÀMETRES (els números que pots canviar per ajustar l'algoritme)
    // =====================================================================================

    /** Quant pesa la part de cors dins la puntuació total. */
    static final double HEARTS_WEIGHT = 1.0;

    /**
     * Quant pesa la part de comentaris: la MEITAT que els cors.
     * Els comentaris es calculen amb la seua regla i DESPRÉS la part de comentaris es multiplica per 0,5
     * (és a dir, es divideix entre dos) abans de sumar-la a la nota.
     */
    static final double COMMENTS_WEIGHT = 0.5;

    /**
     * Quant pesa la presència de la gent.
     *   - 0   -> la presència no importa: només compten cors i comentaris.
     *   - alt -> importa més que tothom aparega, encara que la foto tinga pocs cors.
     * Aquest és el número més delicat: convé ajustar-lo mirant el Wrapped amb dades reals.
     */
    static final double PRESENCE_WEIGHT = 1.0;

    /**
     * L'extra que reben les fotos d'un event programat, en proporció a la seua nota.
     *   0,10 = un 10% més (una nota de 5,0 passa a 5,5).
     * Posa 0 per a desactivar-lo. Com que és un percentatge, una foto amb nota 0 continua tenint 0.
     */
    static final double PLANNED_BONUS = 0.10;

    /**
     * Màxim de comentaris que una MATEIXA persona pot fer comptar en UNA MATEIXA foto
     * (sumant els que ha escrit a la foto i els que ha escrit a l'event). Del 4t en endavant, no sumen.
     */
    static final int MAX_VALID_COMMENTS = 3;

    // =====================================================================================
    // 3. LA REGLA QUE ES REPETEIX: EL PES D'UNA ACCIÓ
    // =====================================================================================

    /**
     * El pes de cada acció d'una persona que n'ha fet {@code times} en total: 1 / √times.
     *
     *   times = 1  -> 1,00      times = 4  -> 0,50      times = 16 -> 0,25
     *
     * Cada acció val menys, però en total la persona aporta més: times * (1/√times) = √times.
     * Si encara no n'ha fet cap (o no el coneixem), el pes és 0: no hi ha res a comptar.
     */
    static double weight(int times) {
        return times <= 0 ? 0 : 1.0 / Math.sqrt(times);
    }

    // =====================================================================================
    // 4. L'ALGORITME
    // =====================================================================================

    /** Com selectPhotos, però sense comentaris d'event (només els de les fotos). */
    public List<Photo> selectPhotos(List<Photo> candidates, int howMany, int maxPerEvent) {
        return selectPhotos(candidates, Map.of(), howMany, maxPerEvent);
    }

    /**
     * Tria les millors fotos per al Wrapped.
     *
     * @param candidates         totes les fotos entre les quals es pot triar
     * @param eventCommentAuthors per a cada event, qui ha escrit cada comentari DE L'EVENT (un element per
     *                           comentari). Aquests comentaris compten per a TOTES les fotos de l'event.
     * @param howMany            quantes fotos volem com a màxim (per exemple 8)
     * @param maxPerEvent        màxim de fotos d'un mateix event (per exemple 2)
     * @return les fotos triades, de la millor a la pitjor
     */
    public List<Photo> selectPhotos(List<Photo> candidates, Map<Long, List<Long>> eventCommentAuthors,
                                    int howMany, int maxPerEvent) {

        // PAS 1: comptem, per a cada persona, quants cors ha donat i en quants events apareix.
        // Això ens dona el pes (1/√N) de cada persona.
        Stats stats = stats(candidates);

        // PAS 2: posem la puntuació a cada foto.
        List<Scored> scored = new ArrayList<>();
        for (Photo photo : candidates) {
            scored.add(new Scored(photo, score(photo, stats, eventCommentAuthors).total()));
        }

        // PAS 3: ordenem de més a menys puntuació.
        // Si dues fotos tenen la mateixa puntuació, guanya la de l'id més baix (així el resultat
        // és sempre el mateix per a les mateixes dades, sense atzar).
        scored.sort(Comparator
                .comparingDouble((Scored s) -> s.score()).reversed()
                .thenComparingLong(s -> s.photo().id()));

        // PAS 4: triem des de dalt, saltant-nos les fotos d'events que ja estan "plens".
        List<Photo> chosen = new ArrayList<>();
        Map<Long, Integer> chosenPerEvent = new HashMap<>();   // event -> quantes fotos ja n'hem triat
        for (Scored s : scored) {
            if (chosen.size() >= howMany) break;
            int alreadyFromThisEvent = chosenPerEvent.getOrDefault(s.photo().eventId(), 0);
            if (alreadyFromThisEvent >= maxPerEvent) continue;   // aquest event ja té prou fotos
            chosen.add(s.photo());
            chosenPerEvent.put(s.photo().eventId(), alreadyFromThisEvent + 1);
        }
        return chosen;
    }

    /**
     * Els "comptadors de tot l'any": quantes vegades ha fet cada persona cada cosa.
     * Es calculen UNA vegada mirant totes les fotos, i després serveixen per puntuar cada foto.
     * (Els comentaris no hi són: es compten foto per foto, no en tot l'any.)
     *
     * @param eventsPerPerson persona -> en quants EVENTS diferents apareix
     * @param heartsPerVoter  persona -> quants cors ha donat en total (un 2 compta com 2)
     */
    public record Stats(Map<Long, Integer> eventsPerPerson, Map<Long, Integer> heartsPerVoter) {}

    public Stats stats(List<Photo> photos) {
        Map<Long, Set<Long>> eventsOfPerson = new HashMap<>();   // persona -> conjunt d'events (sense repetir)
        Map<Long, Integer> heartsPerVoter = new HashMap<>();

        for (Photo photo : photos) {
            // Presència: apuntem l'event de la foto a cadascuna de les persones que hi apareixen.
            // Com que és un CONJUNT, 10 fotos del mateix event només compten com 1 event.
            for (Long personId : distinct(photo.peopleIds())) {
                eventsOfPerson.computeIfAbsent(personId, id -> new HashSet<>()).add(photo.eventId());
            }
            // Cors: sumem els cors que cada persona ha donat (1 o 2 per foto).
            if (photo.hearts() != null) {
                for (HeartGiven given : photo.hearts()) {
                    if (given.hearts() > 0) heartsPerVoter.merge(given.userId(), given.hearts(), Integer::sum);
                }
            }
        }

        Map<Long, Integer> eventsPerPerson = new HashMap<>();
        eventsOfPerson.forEach((personId, events) -> eventsPerPerson.put(personId, events.size()));
        return new Stats(eventsPerPerson, heartsPerVoter);
    }

    /** Com score(photo, stats, eventCommentAuthors), però sense comentaris d'event. */
    public Score score(Photo photo, Stats stats) {
        return score(photo, stats, Map.of());
    }

    /**
     * La puntuació d'UNA foto, desglossada en les seues parts (per poder-la ensenyar
     * a una pantalla de depuració o a les proves).
     *
     *   cors       = suma, per cada persona que n'ha donat, de  (cors donats a ESTA foto) * pes(cors totals de la persona)
     *   comentaris = suma, per cada persona que ha comentat, de arrel(comentaris vàlids de la persona en esta foto)
     *   presència  = suma, per cada persona de la foto, de      pes(events on ix la persona)
     *
     * Els comentaris vàlids d'una persona en una foto són els que ha escrit a la foto MÉS els que ha escrit a
     * l'event (propis i heretats compten igual), amb un màxim de MAX_VALID_COMMENTS.
     */
    public Score score(Photo photo, Stats stats, Map<Long, List<Long>> eventCommentAuthors) {
        double hearts = 0;
        if (photo.hearts() != null) {
            for (HeartGiven given : photo.hearts()) {
                if (given.hearts() <= 0) continue;
                hearts += given.hearts() * weight(stats.heartsPerVoter().getOrDefault(given.userId(), 0));
            }
        }

        double comments = commentsPoints(photo, eventCommentAuthors);

        double presence = 0;
        for (Long personId : distinct(photo.peopleIds())) {
            presence += weight(stats.eventsPerPerson().getOrDefault(personId, 0));
        }

        return new Score(hearts, comments, presence, photo.plannedEvent());
    }

    /**
     * La part de comentaris d'una foto.
     *
     * PAS A: per a cada persona, comptem quants comentaris ha fet en esta foto: els de la foto + els de l'event.
     * PAS B: només en comptem 3 com a màxim (MAX_VALID_COMMENTS).
     * PAS C: cada comentari val 1/√n (n = els vàlids de la persona), així que la persona aporta n * 1/√n = √n:
     *        1 comentari -> 1,00 · 2 -> 1,41 · 3 -> 1,73.
     * PAS D: sumem totes les persones. Per això tres persones diferents (1 + 1 + 1 = 3) valen més que una
     *        sola persona amb tres comentaris (1,73): es premia que comente gent diferent.
     */
    private double commentsPoints(Photo photo, Map<Long, List<Long>> eventCommentAuthors) {
        Map<Long, Integer> commentsOfPerson = new HashMap<>();
        if (photo.commentAuthorIds() != null) {
            for (Long authorId : photo.commentAuthorIds()) commentsOfPerson.merge(authorId, 1, Integer::sum);
        }
        List<Long> inherited = eventCommentAuthors == null ? null : eventCommentAuthors.get(photo.eventId());
        if (inherited != null) {
            for (Long authorId : inherited) commentsOfPerson.merge(authorId, 1, Integer::sum);
        }

        double points = 0;
        for (int written : commentsOfPerson.values()) {
            int valid = Math.min(written, MAX_VALID_COMMENTS);
            points += valid * weight(valid);   // = arrel(valid)
        }
        return points;
    }

    /**
     * La puntuació d'una foto en les seues tres parts (ja sense multiplicar pels pesos de dalt),
     * i si l'event era programat.
     */
    public record Score(double hearts, double comments, double presence, boolean planned) {
        /**
         * La puntuació final: cada part multiplicada pel seu pes, i després, si l'event era programat,
         * tot multiplicat per (1 + PLANNED_BONUS).
         */
        public double total() {
            double base = HEARTS_WEIGHT * hearts + COMMENTS_WEIGHT * comments + PRESENCE_WEIGHT * presence;
            return planned ? base * (1 + PLANNED_BONUS) : base;
        }
    }

    /** Les persones d'una llista sense repeticions (i sense errors si la llista és null). */
    private static Set<Long> distinct(List<Long> ids) {
        return ids == null ? Set.of() : new HashSet<>(ids);
    }

    /** Una foto amb la seua puntuació, només per a ordenar. */
    private record Scored(Photo photo, double score) {}

    // =====================================================================================
    // 5. IDEES PER A MODIFICAR-LO (de més simple a més elaborada)
    // =====================================================================================
    //
    //  - Canvia els pesos de dalt (HEARTS_WEIGHT, COMMENTS_WEIGHT, PRESENCE_WEIGHT, PLANNED_BONUS) i mira el resultat.
    //  - Canvia la funció weight(): amb 1/N^0,3 (en lloc de 1/√N) cada acció val menys poc a poc;
    //    amb 1/N, el total d'una persona sempre és 1 (cada persona té "un punt" per repartir).
    //  - Canvia MAX_VALID_COMMENTS, o fes que els comentaris valguen una llista fixa (1,0 · 0,5 · 0,25).
    //  - Fes que un 2n cor valga més que el doble d'un cor (per exemple 1 -> 1 punt, 2 -> 3 punts).
    //  - Versió DINÀMICA de la presència: que a mesura que es trien fotos, la presència de qui ja ix en
    //    fotos triades valga menys (algoritme voraç de cobertura).
    //  - Diversitat: que no es repetisca el mateix tipus de moment (MMR, Maximal Marginal Relevance).
}
