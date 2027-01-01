import { useRef, useState } from 'react';
import {
  createBackup,
  getBackups,
  restoreBackup,
  restoreBackupFile,
} from './api';
import { formatBytes, formatDateTime } from './format';
import { useLoad } from './useLoad';

const CONFIRM =
  'Repor esta cópia? O que está nela é juntado à biblioteca atual e nada é ' +
  'apagado. Antes disso, é guardada uma cópia do estado de agora.';

function formatSize(bytes) {
  return bytes < 1024 * 1024
    ? `${Math.max(1, Math.round(bytes / 1024))} KB`
    : formatBytes(bytes);
}

function BackupsPage() {
  const initial = useLoad(getBackups);
  const [changed, setChanged] = useState(null);
  const [busy, setBusy] = useState('');
  const [message, setMessage] = useState('');
  const [error, setError] = useState('');
  const fileInput = useRef(null);
  const data = changed ?? initial.data;

  async function run(label, action, done) {
    setBusy(label);
    setMessage('');
    setError('');
    try {
      await action();
      setMessage(done);
      setChanged(await getBackups());
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy('');
    }
  }

  function restore(action) {
    if (window.confirm(CONFIRM)) {
      run('A repor a cópia…', action, 'Cópia reposta.');
    }
  }

  return (
    <div className="page">
      <header className="header">
        <h2>Cópias de segurança</h2>
      </header>

      <div className="backups">
        <p>
          Uma vez por dia, o MangaHub guarda a biblioteca, os capítulos lidos,
          os scores e o tempo de leitura. Ficam as últimas 14 cópias. A app
          Android leva a mais recente para o telemóvel.
        </p>
        {data && (
          <p>
            Pasta: <strong>{data.folder}</strong>
          </p>
        )}

        <div className="install-actions">
          <button
            type="button"
            className="primary-button"
            disabled={Boolean(busy)}
            onClick={() =>
              run('A guardar…', createBackup, 'Cópia guardada.')
            }
          >
            Guardar agora
          </button>
          <button
            type="button"
            className="quiet-button"
            disabled={Boolean(busy)}
            onClick={() => fileInput.current.click()}
          >
            Repor de um ficheiro
          </button>
          <input
            ref={fileInput}
            type="file"
            accept=".zip"
            hidden
            onChange={(event) => {
              const [file] = event.target.files;
              event.target.value = '';
              if (file) restore(() => restoreBackupFile(file));
            }}
          />
        </div>

        <p role="status">{busy || message}</p>
        {(error || initial.error) && (
          <p className="error-message" role="alert">
            {error || initial.error}
          </p>
        )}

        {data?.backups.length === 0 && <p>Ainda não há cópias.</p>}
        <ul className="backup-list">
          {data?.backups.map((backup) => (
            <li key={backup.name}>
              <span>{formatDateTime(backup.at)}</span>
              <span>{formatSize(backup.bytes)}</span>
              <button
                type="button"
                className="link-button"
                aria-label={`Repor a cópia de ${formatDateTime(backup.at)}`}
                disabled={Boolean(busy)}
                onClick={() => restore(() => restoreBackup(backup.name))}
              >
                Repor
              </button>
            </li>
          ))}
        </ul>
      </div>
    </div>
  );
}

export default BackupsPage;
