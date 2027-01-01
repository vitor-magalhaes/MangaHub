import { useState } from 'react';
import { CheckIcon } from './icons';

const dateFormat = new Intl.DateTimeFormat('pt-PT', {
  dateStyle: 'medium',
});

function ChapterMeta({ chapter }) {
  const inProgress = !chapter.read && chapter.lastPageRead > 0;

  return (
    <span className="chapter-meta">
      {inProgress && (
        <span className="chapter-progress">
          Página {chapter.lastPageRead + 1} ·{' '}
        </span>
      )}
      {[
        chapter.read && 'Lido',
        chapter.scanlator !== 'Unknown' && chapter.scanlator,
        chapter.uploadedAt && dateFormat.format(new Date(chapter.uploadedAt)),
      ]
        .filter(Boolean)
        .join(' · ')}
    </span>
  );
}

// Os capítulos vêm do mais recente para o mais antigo
function ChapterList({ chapters, onMark }) {
  const [lastMarked, setLastMarked] = useState(null);
  const [error, setError] = useState('');

  if (chapters.length === 0) {
    return <p>Este manga ainda não tem capítulos.</p>;
  }

  async function mark(ids, read, marked) {
    setError('');
    try {
      await onMark(ids, read);
      setLastMarked(marked);
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <>
      {error && (
        <p className="error-message" role="alert">
          {error}
        </p>
      )}
      <ul className="chapter-list">
        {chapters.map((chapter, index) => {
          const name = chapter.name ?? `Capítulo ${chapter.number}`;
          const older =
            lastMarked === chapter.id
              ? chapters
                  .slice(index + 1)
                  .filter((other) => !other.read)
                  .map((other) => other.id)
              : [];

          return (
            <li key={chapter.id}>
              <div className="chapter-row">
                <a
                  href={`#/capitulo/${chapter.id}`}
                  className={chapter.read ? 'chapter-read' : undefined}
                >
                  <span>{name}</span>
                  <ChapterMeta chapter={chapter} />
                </a>
                <button
                  type="button"
                  className="mark-button"
                  aria-pressed={chapter.read}
                  aria-label={`${name}: lido`}
                  title={
                    chapter.read ? 'Marcar como não lido' : 'Marcar como lido'
                  }
                  onClick={() =>
                    mark(
                      [chapter.id],
                      !chapter.read,
                      chapter.read ? null : chapter.id
                    )
                  }
                >
                  <CheckIcon />
                </button>
              </div>

              {older.length > 0 && (
                <button
                  type="button"
                  className="link-button mark-older"
                  onClick={() => mark(older, true, null)}
                >
                  {older.length === 1
                    ? 'Marcar também o anterior'
                    : `Marcar também os ${older.length} anteriores`}
                </button>
              )}
            </li>
          );
        })}
      </ul>
    </>
  );
}

export default ChapterList;
