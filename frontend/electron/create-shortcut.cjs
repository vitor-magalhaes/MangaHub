// Cria no ambiente de trabalho um atalho que abre logo a app já compilada.
// Depois de mudar o código, "npm start" volta a compilar.
const { spawnSync } = require('node:child_process');
const path = require('node:path');

const script = `
$ErrorActionPreference = 'Stop'
$desktop = [Environment]::GetFolderPath('Desktop')
$shortcut = (New-Object -ComObject WScript.Shell).CreateShortcut("$desktop\\MangaHub.lnk")
$shortcut.TargetPath = $env:MANGAHUB_ELECTRON
$shortcut.Arguments = '"' + $env:MANGAHUB_APP + '"'
$shortcut.WorkingDirectory = $env:MANGAHUB_APP
$shortcut.IconLocation = "$env:MANGAHUB_APP\\electron\\icon.ico"
$shortcut.Description = 'A tua biblioteca de manga'
$shortcut.Save()
`;

const result = spawnSync(
  'powershell.exe',
  ['-NoProfile', '-NonInteractive', '-Command', script],
  {
    stdio: 'inherit',
    env: {
      ...process.env,
      MANGAHUB_ELECTRON: require('electron'),
      MANGAHUB_APP: path.join(__dirname, '..'),
    },
  }
);

if (result.status !== 0) process.exit(1);
console.log('Atalho criado no ambiente de trabalho.');
