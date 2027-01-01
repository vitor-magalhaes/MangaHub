import { use, useEffect, useState } from 'react';
import { AccessContext } from './access';
import AccessGate from './AccessGate';
import ExplorePage from './ExplorePage';
import HistoryPage from './HistoryPage';
import LibraryPage from './LibraryPage';
import MangaPage from './MangaPage';
import PhonePage from './PhonePage';
import ReaderPage from './ReaderPage';
import StatsPage from './StatsPage';
import UpdatesPage from './UpdatesPage';
import SuwayomiGate from './SuwayomiGate';
import {
  HistoryIcon,
  LibraryIcon,
  PhoneIcon,
  SearchIcon,
  StatsIcon,
  UpdatesIcon,
} from './icons';
import './App.css';

const MENU = [
  { hash: '#/biblioteca', label: 'Biblioteca', Icon: LibraryIcon },
  { hash: '#/atualizacoes', label: 'Atualizações', Icon: UpdatesIcon },
  { hash: '#/explorar', label: 'Explorar', Icon: SearchIcon },
  { hash: '#/historico', label: 'Histórico', Icon: HistoryIcon },
  { hash: '#/estatisticas', label: 'Estatísticas', Icon: StatsIcon },
  {
    hash: '#/telemovel',
    label: 'Telemóvel',
    Icon: PhoneIcon,
    onlyLocal: true,
  },
];

const HOME = '#/biblioteca';

// O endereço #/manga/123 abre a página do manga 123
function getMangaId(hash) {
  return hash.match(/^#\/manga\/(\d+)$/)?.[1] ?? null;
}

// O endereço #/capitulo/123 abre o leitor no capítulo 123
function getChapterId(hash) {
  return hash.match(/^#\/capitulo\/(\d+)$/)?.[1] ?? null;
}

// "list" é a última página do menu visitada, para o botão Voltar
function nextLocation(previous, hash) {
  const mangaId = getMangaId(hash);

  const chapterId = getChapterId(hash);

  if (mangaId || chapterId) {
    return { mangaId, chapterId, list: previous.list };
  }

  const known = MENU.some((item) => item.hash === hash);
  return {
    mangaId: null,
    chapterId: null,
    list: known ? hash : HOME,
  };
}

function Main() {
  const { local } = use(AccessContext);
  const menu = MENU.filter((item) => local || !item.onlyLocal);
  const [{ mangaId, chapterId, list }, setLocation] = useState(() =>
    nextLocation({ list: HOME }, window.location.hash)
  );

  useEffect(() => {
    function handleHashChange() {
      const { hash } = window.location;
      setLocation((previous) => nextLocation(previous, hash));
      window.scrollTo(0, 0);
    }

    window.addEventListener('hashchange', handleHashChange);

    return () =>
      window.removeEventListener('hashchange', handleHashChange);
  }, []);

  const page = mangaId || chapterId ? null : list;

  return (
    <div className="app">
      {chapterId && (
        <ReaderPage key={chapterId} id={chapterId} backHref={list} />
      )}

      <aside className="sidebar" hidden={Boolean(chapterId)}>
        <h1 className="brand">
          <img src="/favicon.svg" alt="" />
          <span>MangaHub</span>
        </h1>

        <nav aria-label="Menu principal">
          {menu.map(({ hash, label, Icon }) => (
            <a
              key={hash}
              href={hash}
              title={label}
              aria-current={page === hash ? 'page' : undefined}
            >
              <Icon />
              <span>{label}</span>
            </a>
          ))}
        </nav>
      </aside>

      <main className="main-content" hidden={Boolean(chapterId)}>
        {/* Fica sempre montada para não perder os resultados da pesquisa */}
        <div hidden={page !== '#/explorar'}>
          <ExplorePage />
        </div>

        {page === '#/biblioteca' && <LibraryPage />}
        {page === '#/atualizacoes' && <UpdatesPage />}
        {page === '#/historico' && <HistoryPage />}
        {page === '#/estatisticas' && <StatsPage />}
        {page === '#/telemovel' && local && <PhonePage />}
        {mangaId && (
          <MangaPage key={mangaId} id={mangaId} backHref={list} />
        )}
      </main>
    </div>
  );
}

function App() {
  return (
    <AccessGate>
      <SuwayomiGate>
        <Main />
      </SuwayomiGate>
    </AccessGate>
  );
}

export default App;
