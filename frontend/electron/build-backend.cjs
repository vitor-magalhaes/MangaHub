// Compila o backend só quando o código é mais recente do que o jar
const { spawnSync } = require('node:child_process');
const fs = require('node:fs');
const path = require('node:path');

const backend = path.join(__dirname, '..', '..', 'mangahub-backend');
const jar = path.join(backend, 'target/mangahub-backend-0.0.1-SNAPSHOT.jar');

const sources = fs
  .readdirSync(path.join(backend, 'src/main'), {
    recursive: true,
    withFileTypes: true,
  })
  .filter((entry) => entry.isFile())
  .map((entry) => path.join(entry.parentPath, entry.name));
sources.push(path.join(backend, 'pom.xml'));

const newest = Math.max(...sources.map((file) => fs.statSync(file).mtimeMs));
const isCurrent = fs.existsSync(jar) && fs.statSync(jar).mtimeMs >= newest;

if (!isCurrent) {
  console.log('A compilar o backend...');
  const result = spawnSync('.\\mvnw.cmd -q -DskipTests package', {
    cwd: backend,
    shell: true,
    stdio: 'inherit',
  });

  if (result.status !== 0) process.exit(result.status ?? 1);

  // O Spring Boot grava o jar com uma data fixa de 1980
  const now = new Date();
  fs.utimesSync(jar, now, now);
}
