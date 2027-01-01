
import { useState } from 'react';
import './App.css';

// MangaFire - English
const SOURCE_ID = '6084907896154116083';

function App() {
  const [query, setQuery] = useState('');
  const [mangas, setMangas] = useState([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [hasSearched, setHasSearched] = useState(false);

  async function searchMangas(event) {
    event.preventDefault();

    if (!query.trim()) return;

    setLoading(true);
    setError('');
    setMangas([]);
    setHasSearched(true);

    try {
      const params = new URLSearchParams({
        sourceId: SOURCE_ID,
        query: query.trim(),
        page: '1',
      });

      const response = await fetch(
        `/api/suwayomi/search?${params}`
      );

      if (!response.ok) {
        throw new Error('Erro ao comunicar com o backend.');
      }

      const result = await response.json();

      if (result.errors?.length > 0) {
        throw new Error(result.errors[0].message);
      }

      const mangaResults =
        result.data?.fetchSourceManga?.mangas ?? [];

      setMangas(mangaResults);
    } catch (err) {
      setError(
        err.message || 'Ocorreu um erro durante a pesquisa.'
      );
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="app">

      {/* Barra lateral */}
      <aside className="sidebar">
        <h1>MangaHub</h1>

        <nav>
          <button type="button">Biblioteca</button>
          <button type="button">Explorar</button>
          <button type="button">Histórico</button>
          <button type="button">Definições</button>
        </nav>
      </aside>

      {/* Conteúdo principal */}
      <main className="main-content">

        {/* Cabeçalho e pesquisa */}
        <header className="header">
          <h2>Explorar Mangas</h2>

          <form
            onSubmit={searchMangas}
            className="search-form"
          >
            <input
              type="text"
              placeholder="Pesquisar mangas..."
              value={query}
              onChange={(event) =>
                setQuery(event.target.value)
              }
            />

            <button
              type="submit"
              disabled={loading}
            >
              {loading ? 'A pesquisar...' : 'Pesquisar'}
            </button>
          </form>
        </header>

        {/* Resultados */}
        <section className="content">
          <h3>Descobre a tua próxima leitura</h3>

          <p>
            Pesquisa mangas nas tuas extensões favoritas.
          </p>

          {/* Mensagem de erro */}
          {error && (
            <p className="error-message">
              {error}
            </p>
          )}

          {/* Indicador de carregamento */}
          {loading && (
            <p>A procurar mangas...</p>
          )}

          {/* Grelha de mangas */}
          {!loading && mangas.length > 0 && (
            <div className="manga-grid">
              {mangas.map((manga) => (
                <div
                  className="manga-card"
                  key={manga.id}
                >
                  <div className="manga-cover">
                    <img
                      src={manga.thumbnailUrl}
                      alt={`Capa de ${manga.title}`}
                      loading="lazy"
                      onError={(event) => {
                        event.currentTarget.style.display = 'none';
                      }}
                    />
                  </div>

                  <h4>{manga.title}</h4>
                </div>
              ))}
            </div>
          )}

          {/* Nenhum resultado */}
          {!loading &&
            hasSearched &&
            mangas.length === 0 &&
            !error && (
              <p>
                Não foram encontrados mangas para esta pesquisa.
              </p>
            )}

          {/* Estado inicial */}
          {!loading && !hasSearched && (
            <p>
              Os resultados da pesquisa aparecem aqui.
            </p>
          )}

        </section>
      </main>
    </div>
  );
}

export default App;
