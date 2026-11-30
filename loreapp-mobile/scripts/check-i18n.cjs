// The app's languages stay complete: same keys and values as English, and every key the code uses exists.
const fs = require('fs');
const path = require('path');

const root = path.join(__dirname, '..', 'src', 'app');
const dir = path.join(root, 'i18n', 'translations');

const flatten = (tree, prefix = '') => Object.entries(tree).flatMap(([key, value]) =>
  typeof value === 'string' ? [[prefix + key, value]] : flatten(value, `${prefix}${key}.`));
const read = file => new Map(flatten(JSON.parse(fs.readFileSync(path.join(dir, file), 'utf8'))));
const values = text => [...new Set([...text.matchAll(/\{(\w+)\s*[,}]/g)].map(m => m[1]))].sort().join();

const english = read('en.json');
const problems = [];
for (const file of fs.readdirSync(dir).filter(f => f.endsWith('.json') && f !== 'en.json')) {
  const other = read(file);
  for (const [key, text] of english) {
    if (!other.has(key)) problems.push(`${file}: missing ${key}`);
    // Words inside plural branches look like values: compare only for texts without them.
    else if (!text.includes('plural') && values(text) !== values(other.get(key))) problems.push(`${file}: different values in ${key}`);
  }
  for (const key of other.keys()) if (!english.has(key)) problems.push(`${file}: ${key} is not in en.json`);
}

const walk = folder => fs.readdirSync(folder, { withFileTypes: true }).flatMap(e =>
  e.isDirectory() ? walk(path.join(folder, e.name)) : [path.join(folder, e.name)]);
const sections = new Set([...english.keys()].map(k => k.split('.')[0]));
for (const file of walk(root).filter(f => /\.(ts|html)$/.test(f))) {
  // Any quoted "section.name" is a key: that also covers t(condition ? 'a.b' : 'a.c').
  for (const [, key] of fs.readFileSync(file, 'utf8').matchAll(/'([a-zA-Z]+\.[\w]+)'/g)) {
    if (sections.has(key.split('.')[0]) && !english.has(key)) problems.push(`${path.relative(root, file)}: unknown key ${key}`);
  }
}

if (problems.length) {
  console.error(problems.join('\n'));
  process.exit(1);
}
console.log(`Languages OK: ${english.size} texts.`);
