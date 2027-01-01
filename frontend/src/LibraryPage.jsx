import { useState } from 'react';
import { getLibrary } from './api';
import CoverSkeletons from './CoverSkeletons';
import MangaCard from './MangaCard';
import { useLoad } from './useLoad';

function LibraryPage() {
  const library = useLoad(getLibrary);
  const [filter, setFilter] = useState('');

  const text = filter.trim().toLowerCase();
  const mangas = (library.data ?? []).filter((manga) =>
    manga.title.toLowerCase().includes(text)
  );

  return (
    <div className="page">
      <header className="header">
        <h2>
          Biblioteca{' '}
          {library.data && (
            <span className="count">{library.data.length}</span>
          )}
        </h2>

        <input
          type="search"
          className="field"
          placeholder="Filtrar por título"
          aria-label="Filtrar por título"
          value={filter}
          onChange={(event) => setFilter(event.target.value)}
        />
      </header>

      {library.loading && (
        <CoverSkeletons count={14} className="manga-grid" />
      )}
      {library.error && (
        <p className="error-message">{library.error}</p>
      )}
      {library.data && mangas.length === 0 && (
        <div className="empty">
          <h3>
            {text ? 'Nenhum manga com esse título' : 'A biblioteca está vazia'}
          </h3>
          <p>
            {text
              ? 'Experimenta outra palavra do título.'
              : 'Os mangas que tens na biblioteca do Suwayomi aparecem aqui.'}
          </p>
        </div>
      )}

      <div className="manga-grid">
        {mangas.map((manga) => (
          <MangaCard key={manga.id} manga={manga} />
        ))}
      </div>
    </div>
  );
}

export default LibraryPage;
