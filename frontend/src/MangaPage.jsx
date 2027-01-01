import { useState } from 'react';
import { getChapters, getManga, saveRead } from './api';
import ChapterList from './ChapterList';
import Cover from './Cover';
import LibraryButton from './LibraryButton';
import ScorePicker from './ScorePicker';
import { useLoad } from './useLoad';

const STATUS_LABELS = {
  ONGOING: 'Em publicação',
  COMPLETED: 'Concluído',
  LICENSED: 'Licenciado',
  PUBLISHING_FINISHED: 'Publicação terminada',
  CANCELLED: 'Cancelado',
  ON_HIATUS: 'Em pausa',
};

// Os capítulos vêm do mais recente para o mais antigo
function getNextToRead(chapters) {
  const lastRead = chapters.findIndex((chapter) => chapter.read);
  return lastRead === -1 ? chapters.at(-1) : chapters[lastRead - 1];
}

function ReadButton({ chapters }) {
  const next = getNextToRead(chapters);
  if (!next) return null;

  const started = chapters.some(
    (chapter) => chapter.read || chapter.lastPageRead > 0
  );

  return (
    <a className="primary-button" href={`#/capitulo/${next.id}`}>
      {started ? 'Continuar a ler' : 'Começar a ler'}: {next.name}
    </a>
  );
}

function Description({ text }) {
  const [open, setOpen] = useState(false);
  // As extensões enviam ligações em Markdown: [nome](endereço)
  const clean = text.replace(/\[([^\]]+)\]\([^)]*\)/g, '$1');
  const isLong = clean.length > 320 || clean.split('\n').length > 4;

  return (
    <div>
      <p
        className={`manga-description ${isLong && !open ? 'clamped' : ''}`}
      >
        {clean}
      </p>
      {isLong && (
        <button
          type="button"
          className="link-button"
          aria-expanded={open}
          onClick={() => setOpen(!open)}
        >
          {open ? 'Ver menos' : 'Ver mais'}
        </button>
      )}
    </div>
  );
}

function MangaDetails({ manga, chapters }) {
  const authors = [...new Set([manga.author, manga.artist])]
    .filter(Boolean)
    .join(', ');

  return (
    <div className="manga-details">
      <Cover url={manga.coverUrl} title={manga.title} />

      <div className="manga-info">
        <div>
          <h2>{manga.title}</h2>
          <p className="manga-byline">
            {[authors, STATUS_LABELS[manga.status]]
              .filter(Boolean)
              .join(' · ')}
          </p>
        </div>

        {manga.genres.length > 0 && (
          <ul className="genre-list">
            {[...new Set(manga.genres)].map((genre) => (
              <li key={genre}>{genre}</li>
            ))}
          </ul>
        )}

        {manga.description && <Description text={manga.description} />}

        <ScorePicker mangaId={manga.id} initialScore={manga.score} />

        <div className="manga-actions">
          {chapters && <ReadButton chapters={chapters} />}
          <LibraryButton
            mangaId={manga.id}
            initialInLibrary={manga.inLibrary}
          />
        </div>
      </div>
    </div>
  );
}

function MangaPage({ id, backHref }) {
  const manga = useLoad(getManga, id);
  const loaded = useLoad(getChapters, id);
  // Capítulos marcados à mão desde que a página abriu
  const [marks, setMarks] = useState({});

  const chapters = {
    ...loaded,
    data: loaded.data?.map((chapter) =>
      chapter.id in marks
        ? {
            ...chapter,
            read: marks[chapter.id],
            lastPageRead: marks[chapter.id] ? chapter.lastPageRead : 0,
          }
        : chapter
    ),
  };

  async function mark(ids, read) {
    await saveRead(ids, read);
    setMarks((previous) => ({
      ...previous,
      ...Object.fromEntries(ids.map((chapterId) => [chapterId, read])),
    }));
  }

  return (
    <div className="page">
      <div className="manga-hero">
        {manga.data?.coverUrl && (
          <div
            className="manga-backdrop"
            style={{ backgroundImage: `url(${manga.data.coverUrl})` }}
          />
        )}

        <a className="back-link" href={backHref}>
          ← Voltar
        </a>

        {manga.loading && <p>A carregar detalhes…</p>}
        {manga.error && (
          <p className="error-message">{manga.error}</p>
        )}
        {manga.data && (
          <MangaDetails manga={manga.data} chapters={chapters.data} />
        )}
      </div>

      <section>
        <h3 className="section-title">
          Capítulos
          {chapters.data && (
            <span className="count">{chapters.data.length}</span>
          )}
        </h3>

        {chapters.loading && (
          <p className="header-note">A carregar capítulos…</p>
        )}
        {chapters.error && (
          <p className="error-message">{chapters.error}</p>
        )}
        {chapters.data && (
          <ChapterList chapters={chapters.data} onMark={mark} />
        )}
      </section>
    </div>
  );
}

export default MangaPage;
