import { useEffect, useState } from 'react';
import Activity from './Activity';
import { checkForUpdates, getUpdates, getUpdateStatus } from './api';

const POLL_INTERVAL = 1500;

const dateFormat = new Intl.DateTimeFormat('pt-PT', {
  dateStyle: 'medium',
  timeStyle: 'short',
});

function UpdatesPage() {
  const [updates, setUpdates] = useState(null);
  const [status, setStatus] = useState(null);
  const [checking, setChecking] = useState(false);
  const [error, setError] = useState('');

  // Enquanto houver uma procura a decorrer, acompanha o progresso
  useEffect(() => {
    let active = true;
    let timer;

    async function refresh() {
      try {
        const nextStatus = await getUpdateStatus();
        const nextUpdates = await getUpdates();
        if (!active) return;

        setStatus(nextStatus);
        setUpdates(nextUpdates);
        setChecking(nextStatus.running);

        if (nextStatus.running) {
          timer = setTimeout(refresh, POLL_INTERVAL);
        }
      } catch (err) {
        if (!active) return;
        setError(err.message);
        setChecking(false);
      }
    }

    // Dá tempo ao Suwayomi para começar a procura
    timer = setTimeout(refresh, checking ? POLL_INTERVAL : 0);

    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [checking]);

  async function handleCheck() {
    setError('');

    try {
      await checkForUpdates();
      setChecking(true);
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <div className="page">
      <header className="header">
        <div>
          <h2>Atualizações</h2>
          {status?.lastCheckedAt && (
            <p className="header-note">
              Última procura:{' '}
              {dateFormat.format(new Date(status.lastCheckedAt))}
            </p>
          )}
        </div>

        <button
          type="button"
          className="primary-button"
          onClick={handleCheck}
          disabled={checking}
        >
          {checking
            ? `A procurar… ${status?.running ? `${status.finished}/${status.total}` : ''}`
            : 'Procurar atualizações'}
        </button>
      </header>

      {error && <p className="error-message">{error}</p>}
      {!updates && !error && (
        <p className="header-note">A carregar atualizações…</p>
      )}
      {updates?.length === 0 && (
        <div className="empty">
          <h3>Está tudo em dia</h3>
          <p>
            Os capítulos novos dos mangas da tua biblioteca aparecem aqui.
          </p>
        </div>
      )}

      <Activity
        dimRead
        items={(updates ?? []).map((manga) => ({
          mangaId: manga.id,
          title: manga.title,
          coverUrl: manga.coverUrl,
          date: manga.updatedAt,
          chapters: manga.chapters,
        }))}
      />
    </div>
  );
}

export default UpdatesPage;
