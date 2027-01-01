import { useEffect, useRef, useState } from 'react';
import { getSources, searchMangas } from './api';
import CoverSkeletons from './CoverSkeletons';
import MangaCard from './MangaCard';

const ALL_SOURCES = 'all';

function sourceLabel(source) {
  return `${source.name} (${source.language.toUpperCase()})`;
}

// Com várias extensões, cada uma ocupa uma linha; sozinha, usa a grelha
function SourceResults({ source, result, alone }) {
  const layout = alone ? 'manga-grid' : 'manga-row';
  const total = result?.mangas?.length;

  return (
    <section className="source-results">
      <h3>
        {sourceLabel(source)}
        {total > 0 && (
          <span>{total === 1 ? '1 resultado' : `${total} resultados`}</span>
        )}
      </h3>

      {!result && <CoverSkeletons count={6} className={layout} />}
      {result?.error && (
        <p className="error-message">{result.error}</p>
      )}
      {total === 0 && <p>Sem resultados.</p>}
      {total > 0 && (
        <div className={layout}>
          {result.mangas.map((manga) => (
            <MangaCard key={manga.id} manga={manga} />
          ))}
        </div>
      )}
    </section>
  );
}

function ExplorePage() {
  const [sources, setSources] = useState([]);
  const [sourceId, setSourceId] = useState(ALL_SOURCES);
  const [query, setQuery] = useState('');
  const [searched, setSearched] = useState([]);
  const [results, setResults] = useState({});
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const searchNumber = useRef(0);

  useEffect(() => {
    getSources().then(setSources, (err) => setError(err.message));
  }, []);

  async function handleSearch(event) {
    event.preventDefault();

    const text = query.trim();
    if (!text) return;

    searchNumber.current += 1;
    const current = searchNumber.current;

    setLoading(true);
    setError('');
    setResults({});
    setSearched([]);

    try {
      // Se o Suwayomi estava desligado ao abrir, tentar outra vez
      let available = sources;
      if (available.length === 0) {
        available = await getSources();
        setSources(available);
      }

      if (available.length === 0) {
        throw new Error('Não há extensões instaladas no Suwayomi.');
      }

      const selected = available.filter(
        (source) =>
          sourceId === ALL_SOURCES || source.id === sourceId
      );
      setSearched(selected);

      // Cada fonte aparece assim que responde; uma falha não afeta as outras
      await Promise.all(
        selected.map(async (source) => {
          const result = await searchMangas(source.id, text).catch(
            (err) => ({ error: err.message })
          );

          if (searchNumber.current === current) {
            setResults((previous) => ({
              ...previous,
              [source.id]: result,
            }));
          }
        })
      );
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="page">
      <header className="header">
        <h2>Explorar</h2>

        <form onSubmit={handleSearch} className="search-form">
          <select
            className="field"
            aria-label="Extensão"
            value={sourceId}
            onChange={(event) => setSourceId(event.target.value)}
          >
            <option value={ALL_SOURCES}>Todas as extensões</option>
            {sources.map((source) => (
              <option key={source.id} value={source.id}>
                {sourceLabel(source)}
              </option>
            ))}
          </select>

          <input
            type="search"
            className="field"
            placeholder="Pesquisar mangas"
            aria-label="Pesquisar mangas"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
          />

          <button
            type="submit"
            className="primary-button"
            disabled={loading}
          >
            {loading ? 'A pesquisar…' : 'Pesquisar'}
          </button>
        </form>
      </header>

      {error && <p className="error-message">{error}</p>}

      {searched.length === 0 && !loading && !error && (
        <div className="empty">
          <h3>Descobre a tua próxima leitura</h3>
          <p>
            Escreve um título para o procurares em todas as tuas extensões
            ao mesmo tempo.
          </p>
        </div>
      )}

      {searched.map((source) => (
        <SourceResults
          key={source.id}
          source={source}
          result={results[source.id]}
          alone={searched.length === 1}
        />
      ))}
    </div>
  );
}

export default ExplorePage;
