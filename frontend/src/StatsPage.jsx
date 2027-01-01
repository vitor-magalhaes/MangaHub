import { useState } from 'react';
import { getStats } from './api';
import { BarList, ColumnChart, Heatmap } from './charts';
import Cover from './Cover';
import { useLoad } from './useLoad';

const number = new Intl.NumberFormat('pt-PT');
const decimal = new Intl.NumberFormat('pt-PT', {
  minimumFractionDigits: 1,
  maximumFractionDigits: 1,
});
const dateFormat = new Intl.DateTimeFormat('pt-PT', { dateStyle: 'long' });
const relativeFormat = new Intl.RelativeTimeFormat('pt-PT');
const monthName = new Intl.DateTimeFormat('pt-PT', { month: 'long' });

const WEEKDAYS = [
  'Segunda-feira',
  'Terça-feira',
  'Quarta-feira',
  'Quinta-feira',
  'Sexta-feira',
  'Sábado',
  'Domingo',
];

const MIN_CHAPTERS = 20;
const CHAPTERS = ['capítulo', 'capítulos'];
const toBars = (items) =>
  items.map((item) => ({ name: item.name, value: item.count }));

function formatDuration(seconds) {
  const minutes = Math.round(seconds / 60);
  if (minutes < 60) return `${minutes} min`;
  return `${Math.floor(minutes / 60)} h ${minutes % 60} min`;
}

function monthsAgo(date) {
  const months = Math.round((Date.now() - new Date(date)) / (30.4 * 864e5));
  return relativeFormat.format(-months, 'month');
}

function Figures({ items }) {
  return (
    <dl className="figures">
      {items.map(({ label, value, note }) => (
        <div key={label}>
          <dt>{label}</dt>
          <dd>{value}</dd>
          {note && <p>{note}</p>}
        </div>
      ))}
    </dl>
  );
}

function YearRecap({ data }) {
  const [first, ...others] = data.topMangas;

  return (
    <section className="recap" aria-label={`O teu ano de ${data.year}`}>
      <div className="recap-main">
        <h3>O teu {data.year} em manga</h3>
        <p className="recap-number">{number.format(data.chapters)}</p>
        <p>
          {data.chapters === 1 ? 'capítulo' : 'capítulos'} de {data.mangas}{' '}
          {data.mangas === 1 ? 'manga' : 'mangas'}, em {data.activeDays}{' '}
          {data.activeDays === 1 ? 'dia' : 'dias'} de leitura. O mês mais
          forte foi {monthName.format(new Date(2000, data.busiestMonth - 1))}.
        </p>
        {data.topGenres.length > 0 && (
          <p>
            Andaste sobretudo por{' '}
            <strong>
              {data.topGenres.map((genre) => genre.name).join(', ')}
            </strong>
            .
          </p>
        )}
      </div>

      {first && (
        <ol className="recap-covers">
          {[first, ...others].map((manga) => (
            <li key={manga.id}>
              <a href={`#/manga/${manga.id}`} title={manga.title}>
                <Cover url={manga.coverUrl} title={manga.title} />
                <span>{manga.chapters} cap.</span>
              </a>
            </li>
          ))}
        </ol>
      )}
    </section>
  );
}

function Activity({ stats }) {
  // Em janeiro, o ano anterior ainda é o mais interessante de ver
  const initial =
    stats.years.find((item) => item.chapters >= MIN_CHAPTERS) ??
    stats.years[0];
  const [year, setYear] = useState(initial?.year);
  const data = stats.years.find((item) => item.year === year);

  return (
    <>
      <section className="stats-section">
        <div className="stats-heading">
          <h3>Atividade</h3>
          {stats.years.length > 1 && (
            <select
              className="field"
              aria-label="Ano"
              value={year}
              onChange={(event) => setYear(Number(event.target.value))}
            >
              {stats.years.map((item) => (
                <option key={item.year}>{item.year}</option>
              ))}
            </select>
          )}
        </div>

        {data ? (
          <Heatmap key={year} year={year} days={data.days} />
        ) : (
          <p className="header-note">
            Os dias em que leres aparecem aqui.
          </p>
        )}

        {stats.totals.withoutDate > 0 && (
          <p className="header-note">
            {number.format(stats.totals.withoutDate)} capítulos foram
            marcados como lidos em bloco ou não têm data. Contam para os
            totais, mas não para a atividade nem para os hábitos.
          </p>
        )}
      </section>

      {data && <YearRecap data={data} />}
    </>
  );
}

function Habits({ stats }) {
  return (
    <section className="stats-section">
      <h3>Hábitos</h3>
      <Figures
        items={[
          { label: 'Dias seguidos agora', value: stats.streak.current },
          { label: 'Recorde de dias seguidos', value: stats.streak.best },
          { label: 'Dias com leitura', value: stats.streak.activeDays },
        ]}
      />
      <div className="chart-pair">
        <ColumnChart
          title="Dia da semana"
          unit={CHAPTERS}
          data={stats.weekdays.map((value, index) => ({
            name: WEEKDAYS[index],
            label: WEEKDAYS[index].slice(0, 3),
            value,
          }))}
        />
        <ColumnChart
          title="Hora do dia"
          unit={CHAPTERS}
          every={3}
          data={stats.hours.map((value, hour) => ({
            name: `Entre as ${hour}h e as ${hour + 1}h`,
            label: `${hour}h`,
            value,
          }))}
        />
      </div>
    </section>
  );
}

function Scores({ scores }) {
  return (
    <section className="stats-section">
      <h3>Os teus scores</h3>
      {scores.count === 0 ? (
        <p className="header-note">
          Ainda não deste scores. Abre um manga e dá-lhe uma nota de 1 a 10.
        </p>
      ) : (
        <>
          <Figures
            items={[
              { label: 'Média', value: decimal.format(scores.average) },
              { label: 'Mangas com score', value: scores.count },
            ]}
          />
          <div className="chart-pair">
            <ColumnChart
              title="Distribuição"
              unit={['manga', 'mangas']}
              data={scores.distribution.map((value, index) => ({
                name: `Score ${index + 1}`,
                label: index + 1,
                value,
              }))}
            />
            {scores.genres.length > 0 && (
              <BarList
                title="Géneros a que dás melhor nota"
                max={10}
                format={decimal.format}
                data={scores.genres.map((genre) => ({
                  name: genre.name,
                  value: genre.average,
                }))}
              />
            )}
          </div>
        </>
      )}
    </section>
  );
}

function ReadingTime({ reading }) {
  const days = Object.keys(reading.secondsByDay).length;

  return (
    <section className="stats-section">
      <h3>Tempo de leitura</h3>
      {reading.since ? (
        <>
          <Figures
            items={[
              { label: 'Total', value: formatDuration(reading.seconds) },
              {
                label: 'Por dia de leitura',
                value: formatDuration(reading.seconds / days),
              },
              {
                label: 'Páginas vistas',
                value: number.format(reading.pages),
              },
              { label: 'Releituras', value: reading.rereads },
            ]}
          />
          <p className="header-note">
            A contar desde{' '}
            {dateFormat.format(new Date(`${reading.since}T00:00`))}.
          </p>
        </>
      ) : (
        <p className="header-note">
          A contagem começa no próximo capítulo que leres aqui.
        </p>
      )}
    </section>
  );
}

function Forgotten({ mangas }) {
  if (mangas.length === 0) return null;

  return (
    <section className="stats-section">
      <h3>Ficaram à tua espera</h3>
      <p className="header-note">
        Mangas que não abres há mais de dois meses e têm capítulos por ler.
      </p>
      <div className="manga-row forgotten">
        {mangas.map((manga) => (
          <a
            key={manga.id}
            className="manga-card"
            href={`#/manga/${manga.id}`}
          >
            <Cover url={manga.coverUrl} title={manga.title}>
              <span className="unread-badge">{manga.unreadCount}</span>
            </Cover>
            <h4>{manga.title}</h4>
            <p>{monthsAgo(manga.lastReadAt)}</p>
          </a>
        ))}
      </div>
    </section>
  );
}

function StatsPage() {
  const { data: stats, loading, error } = useLoad(getStats);

  return (
    <div className="page">
      <header className="header">
        <h2>Estatísticas</h2>
      </header>

      {loading && <p className="header-note">A fazer as contas…</p>}
      {error && <p className="error-message">{error}</p>}

      {stats && (
        <>
          <Figures
            items={[
              {
                label: 'Capítulos lidos',
                value: number.format(stats.totals.chapters),
              },
              { label: 'Mangas começados', value: stats.totals.started },
              { label: 'Em dia', value: stats.totals.caughtUp },
              { label: 'Por acabar', value: stats.totals.unfinished },
              { label: 'Por começar', value: stats.totals.notStarted },
            ]}
          />
          <Activity stats={stats} />
          <Habits stats={stats} />

          <section className="stats-section">
            <h3>Gostos</h3>
            <div className="chart-pair">
              <BarList
                title="Géneros, por capítulos lidos"
                data={toBars(stats.genres)}
              />
              <BarList
                title="Extensões, por capítulos lidos"
                data={toBars(stats.sources)}
              />
            </div>
          </section>

          <Scores scores={stats.scores} />
          <ReadingTime reading={stats.reading} />
          <Forgotten mangas={stats.forgotten} />
        </>
      )}
    </div>
  );
}

export default StatsPage;
