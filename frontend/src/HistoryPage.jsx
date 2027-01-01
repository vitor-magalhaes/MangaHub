import { useState } from 'react';
import Activity from './Activity';
import { getHistory } from './api';
import { dayKey } from './days';
import { useLoad } from './useLoad';

// Junta os capítulos do mesmo manga lidos no mesmo dia
function groupEntries(entries) {
  const groups = new Map();

  for (const entry of entries) {
    const key = `${dayKey(entry.readAt)}/${entry.mangaId}`;
    if (!groups.has(key)) {
      groups.set(key, {
        mangaId: entry.mangaId,
        title: entry.mangaTitle,
        coverUrl: entry.coverUrl,
        date: entry.readAt,
        chapters: [],
      });
    }
    groups.get(key).chapters.push({
      id: entry.chapterId,
      name: entry.chapterName,
    });
  }

  return [...groups.values()];
}

function HistoryPage() {
  const first = useLoad(getHistory);
  const [more, setMore] = useState([]);
  const [loadingMore, setLoadingMore] = useState(false);
  const [moreError, setMoreError] = useState('');

  const pages = first.data ? [first.data, ...more] : [];
  const entries = pages.flatMap((page) => page.entries);

  async function loadMore() {
    setLoadingMore(true);
    setMoreError('');

    try {
      const next = await getHistory(pages.length + 1);
      setMore((current) => [...current, next]);
    } catch (err) {
      setMoreError(err.message);
    } finally {
      setLoadingMore(false);
    }
  }

  return (
    <div className="page">
      <header className="header">
        <h2>Histórico</h2>
      </header>

      {first.loading && (
        <p className="header-note">A carregar o histórico…</p>
      )}
      {first.error && <p className="error-message">{first.error}</p>}
      {first.data && entries.length === 0 && (
        <div className="empty">
          <h3>Ainda não leste nada</h3>
          <p>Os capítulos que leres ficam guardados aqui.</p>
        </div>
      )}

      <Activity items={groupEntries(entries)} />

      {moreError && <p className="error-message">{moreError}</p>}

      {pages.at(-1)?.hasNextPage && (
        <button
          type="button"
          className="quiet-button load-more"
          onClick={loadMore}
          disabled={loadingMore}
        >
          {loadingMore ? 'A carregar…' : 'Carregar mais'}
        </button>
      )}
    </div>
  );
}

export default HistoryPage;
