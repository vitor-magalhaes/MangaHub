import { useCallback, useEffect, useRef } from 'react';
import { logReading } from './api';

// Sem mexer na página durante este tempo, considera-se que parou de ler
const IDLE_AFTER = 90_000;
const SEND_EVERY = 60;
const ACTIVITY = ['scroll', 'pointermove', 'pointerdown', 'keydown'];

// Conta o tempo ativo e as páginas vistas, e envia-os aos poucos
export function useReadingTimer(chapterId, mangaId) {
  const seconds = useRef(0);
  const seenPages = useRef(new Set());
  const sentPages = useRef(0);
  const reread = useRef(false);

  const send = useCallback(() => {
    const pages = seenPages.current.size - sentPages.current;
    if (seconds.current === 0) return;

    logReading(chapterId, {
      mangaId,
      seconds: seconds.current,
      pages,
      reread: reread.current,
    });
    seconds.current = 0;
    sentPages.current = seenPages.current.size;
    reread.current = false;
  }, [chapterId, mangaId]);

  useEffect(() => {
    let lastActivity = Date.now();
    const touch = () => {
      lastActivity = Date.now();
    };

    const timer = setInterval(() => {
      const active =
        document.visibilityState === 'visible' &&
        Date.now() - lastActivity < IDLE_AFTER;

      if (active) seconds.current += 1;
      if (seconds.current >= SEND_EVERY) send();
    }, 1000);

    ACTIVITY.forEach((name) =>
      window.addEventListener(name, touch, { passive: true })
    );
    window.addEventListener('pagehide', send);

    return () => {
      clearInterval(timer);
      ACTIVITY.forEach((name) => window.removeEventListener(name, touch));
      window.removeEventListener('pagehide', send);
      send();
    };
  }, [send]);

  const seePage = useCallback((page) => {
    seenPages.current.add(page);
  }, []);

  const finishReread = useCallback(() => {
    reread.current = true;
  }, []);

  return { seePage, finishReread };
}
