package com.loreapp.loreapp.controller;

import com.loreapp.loreapp.dto.response.MusicResponse;
import com.loreapp.loreapp.service.MusicService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/music")
public class MusicController {

    @Autowired private MusicService musicService;

    /** Songs matching a text (only for logged-in users, like everything outside /api/auth). */
    @GetMapping("/search")
    public ResponseEntity<List<MusicResponse>> search(@RequestParam("q") String query) {
        return ResponseEntity.ok(musicService.search(query));
    }
}
