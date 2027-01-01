import { useCallback, useEffect, useRef, useState } from 'react';
import { openChapter, saveProgress } from './api';
import { useLoad } from './useLoad';
import { useReadingTimer } from './useReadingTimer';

const SAVE_DELAY = 800;

function ReaderImage({ src, number, onLoad }) {
  const [attempt, setAttempt] = useState(0);
  const [status, setStatus] = useState('loading');

  return (
    <div className={`reader-page reader-page-${status}`}>
      {status === 'error' ? (
        <button
          type="button"
          className="primary-button"
          onClick={() => {
            setStatus('loading');
            setAttempt(attempt + 1);
          }}
        >
          A página {number} falhou. Tentar outra vez
        </button>
      ) : (
        <img
          src={attempt ? `${src}?tentativa=${attempt}` : src}
          alt={`Página ${number}`}
          loading="lazy"
          onLoad={() => {
            setStatus('loaded');
            onLoad();
          }}
          onError={() => setStatus('error')}
        />
      )}
    </div>
  );
}

function ChapterLinks({ chapter, previousClass, nextClass }) {
  return (
    <nav className="reader-links" aria-label="Capítulos">
      {chapter.previousChapterId && (
        <a
          className={previousClass}
          href={`#/capitulo/${chapter.previousChapterId}`}
        >
          ← Anterior
        </a>
      )}
      {chapter.nextChapterId && (
        <a
          className={nextClass}
          href={`#/capitulo/${chapter.nextChapterId}`}
        >
          Seguinte →
        </a>
      )}
    </nav>
  );
}

function Reader({ chapter }) {
  const total = chapter.pages.length;
  const startPage = chapter.read
    ? 0
    : Math.min(chapter.lastPageRead, Math.max(total - 1, 0));

  const { seePage, finishReread } = useReadingTimer(
    chapter.id,
    chapter.mangaId
  );

  const pagesRef = useRef(null);
  const finishedReread = useRef(false);
  const saved = useRef({ page: startPage, read: chapter.read });
  const pending = useRef(null);
  const timer = useRef(null);
  const [page, setPage] = useState(startPage);
  const [saveError, setSaveError] = useState('');

  const flush = useCallback(() => {
    clearTimeout(timer.current);

    const progress = pending.current;
    if (!progress) return;

    pending.current = null;
    saveProgress(chapter.id, progress).then(
      () => setSaveError(''),
      () => setSaveError('Não foi possível guardar o progresso.')
    );
  }, [chapter.id]);

  const updateProgress = useCallback(() => {
    const elements = [...(pagesRef.current?.children ?? [])];
    if (elements.length === 0) return;

    const middle = window.innerHeight / 2;
    const current = Math.max(
      elements.findLastIndex(
        (element) => element.getBoundingClientRect().top <= middle
      ),
      0
    );
    setPage(current);
    seePage(current);

    // Só conta como lido quando o fim da última imagem foi visto
    const last = elements.at(-1);
    const finished =
      last.classList.contains('reader-page-loaded') &&
      last.getBoundingClientRect().bottom <= window.innerHeight + 2;

    if (finished && chapter.read && !finishedReread.current) {
      finishedReread.current = true;
      finishReread();
    }

    const next = {
      page: finished ? total - 1 : current,
      read: saved.current.read || finished,
    };

    if (
      next.page !== saved.current.page ||
      next.read !== saved.current.read
    ) {
      saved.current = next;
      pending.current = next;
      clearTimeout(timer.current);
      timer.current = setTimeout(flush, SAVE_DELAY);
    }
  }, [flush, total, chapter.read, seePage, finishReread]);

  // Retoma a leitura na página onde ficou
  useEffect(() => {
    if (startPage > 0) {
      pagesRef.current.children[startPage].scrollIntoView();
    }
  }, [startPage]);

  useEffect(() => {
    window.addEventListener('scroll', updateProgress, { passive: true });
    window.addEventListener('pagehide', flush);

    return () => {
      window.removeEventListener('scroll', updateProgress);
      window.removeEventListener('pagehide', flush);
      flush();
    };
  }, [updateProgress, flush]);

  return (
    <>
      <header className="reader-bar">
        <a className="reader-back" href={`#/manga/${chapter.mangaId}`}>
          ← {chapter.mangaTitle}
        </a>
        <p className="reader-position">
          {chapter.name}
          {total > 0 && (
            <span>
              {page + 1} / {total}
            </span>
          )}
        </p>
        <ChapterLinks chapter={chapter} />
        <div
          className="reader-progress"
          style={{ transform: `scaleX(${total ? (page + 1) / total : 0})` }}
        />
      </header>

      {saveError && (
        <p className="error-message reader-message">{saveError}</p>
      )}
      {total === 0 && (
        <p className="reader-message">Este capítulo não tem páginas.</p>
      )}

      <div ref={pagesRef}>
        {chapter.pages.map((src, index) => (
          <ReaderImage
            key={src}
            src={src}
            number={index + 1}
            // Espera que a imagem ocupe o seu espaço antes de medir
            onLoad={() => requestAnimationFrame(updateProgress)}
          />
        ))}
      </div>

      <footer className="reader-end">
        <h3>
          {chapter.nextChapterId
            ? 'Fim do capítulo'
            : 'Chegaste ao capítulo mais recente'}
        </h3>
        <ChapterLinks
          chapter={chapter}
          previousClass="quiet-button"
          nextClass="primary-button"
        />
      </footer>
    </>
  );
}

function ReaderPage({ id, backHref }) {
  const chapter = useLoad(openChapter, id);

  return (
    <main className="reader">
      {chapter.data ? (
        <Reader chapter={chapter.data} />
      ) : (
        <div className="reader-message">
          <a className="back-link" href={backHref}>
            ← Voltar
          </a>
          {chapter.loading && <p>A carregar capítulo…</p>}
          {chapter.error && (
            <p className="error-message">{chapter.error}</p>
          )}
        </div>
      )}
    </main>
  );
}

export default ReaderPage;
