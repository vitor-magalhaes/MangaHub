import { use, useState } from 'react';
import { saveAppLimit, startAppSync } from './api';
import { AccessContext } from './access';
import ConnectForm from './ConnectForm';
import { formatBytes, formatChapters, formatDateTime } from './format';

const LIMITS = [250, 500, 1000, 2000, 4000];
const MB = 1024 * 1024;

function getStatus(app) {
  if (app.sessionExpired) {
    return 'A palavra-passe mudou. Liga outra vez a app, mais abaixo.';
  }
  if (app.syncing) return 'A guardar capítulos do computador…';
  if (app.online) return 'Ligado ao computador. Está tudo em dia.';
  return 'Sem ligação ao computador. Podes ler tudo o que está guardado.';
}

// Página da app Android com o que está guardado para ler sem computador
function SavedPage() {
  const { app, refresh } = use(AccessContext);
  const [error, setError] = useState('');

  async function apply(action) {
    setError('');
    try {
      await action();
      await refresh();
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <div className="page">
      <header className="header">
        <h2>Guardados</h2>
      </header>

      {error && <p className="error-message">{error}</p>}

      <div className="saved">
        <section>
          <h3>{formatChapters(app.saved)}</h3>
          <p role="status">{getStatus(app)}</p>

          <div
            className="saved-bar"
            role="img"
            aria-label={`${formatBytes(app.bytes)} de ${formatBytes(app.limit)}`}
          >
            <div
              style={{ width: `${Math.min(100, (app.bytes / app.limit) * 100)}%` }}
            />
          </div>
          <p>
            {formatBytes(app.bytes)} de {formatBytes(app.limit)}
            {app.lastSync > 0 && ` · ${formatDateTime(app.lastSync)}`}
          </p>
          {app.backupDate && (
            <p>
              Cópia de segurança de {formatDateTime(app.backupDate)}, em
              Transferências/MangaHub.
            </p>
          )}
          {app.pending > 0 && (
            <p>
              O que leste sem ligação é enviado quando o computador voltar.
            </p>
          )}

          {app.online && (
            <button
              type="button"
              className="primary-button"
              disabled={app.syncing}
              onClick={() => apply(startAppSync)}
            >
              {app.syncing ? 'A guardar…' : 'Guardar agora'}
            </button>
          )}
        </section>

        <section>
          <h4>
            <label htmlFor="limit">Espaço no telemóvel</label>
          </h4>
          <select
            id="limit"
            className="field"
            value={Math.round(app.limit / MB)}
            onChange={(event) =>
              apply(() => saveAppLimit(Number(event.target.value)))
            }
          >
            {LIMITS.map((limit) => (
              <option key={limit} value={limit}>
                {formatBytes(limit * MB)}
              </option>
            ))}
          </select>
          <p>
            Guarda primeiro o próximo capítulo de cada manga, depois o
            segundo, e assim por diante, até encher este espaço. Os lidos são
            apagados, e os que não leres saem ao fim de 7 dias.
          </p>
        </section>

        <details open={app.sessionExpired || undefined}>
          <summary>Mudar a ligação ao computador</summary>
          <ConnectForm
            initialAddress={app.suggestedAddress ?? app.address}
            onConnected={refresh}
          />
        </details>
      </div>
    </div>
  );
}

export default SavedPage;
