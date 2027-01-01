import { useState } from 'react';

const dayFormat = new Intl.DateTimeFormat('pt-PT', {
  day: 'numeric',
  month: 'long',
});
const monthFormat = new Intl.DateTimeFormat('pt-PT', { month: 'short' });
const number = new Intl.NumberFormat('pt-PT');

function plural(count, one, many) {
  return `${number.format(count)} ${count === 1 ? one : many}`;
}

// Colunas: o valor do máximo está sempre visível, os outros ao apontar
export function ColumnChart({ title, data, unit, every = 1 }) {
  const [selected, setSelected] = useState(null);
  const max = Math.max(...data.map((item) => item.value), 1);
  const highest = data.findIndex((item) => item.value === max);
  const shown = selected ?? highest;

  return (
    <figure className="chart">
      <figcaption>
        <h4>{title}</h4>
        <p>
          {shown >= 0 &&
            `${data[shown].name}: ${plural(data[shown].value, ...unit)}`}
        </p>
      </figcaption>

      <div
        className="columns"
        aria-hidden="true"
        onPointerLeave={() => setSelected(null)}
      >
        {data.map((item, index) => (
          <div
            key={item.name}
            className={`column ${index === shown ? 'column-shown' : ''}`}
            onPointerEnter={() => setSelected(index)}
            onClick={() => setSelected(index)}
          >
            <div className="column-track">
              <div
                className="column-bar"
                style={{ height: `${(item.value / max) * 100}%` }}
              />
            </div>
            <span>{index % every === 0 ? item.label : ''}</span>
          </div>
        ))}
      </div>

      {/* As tabelas ignoram a altura, por isso é o div que as esconde */}
      <div className="visually-hidden">
        <table>
          <caption>{title}</caption>
          <tbody>
            {data.map((item) => (
              <tr key={item.name}>
                <th scope="row">{item.name}</th>
                <td>{item.value}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </figure>
  );
}

export function BarList({ title, data, format = number.format, max }) {
  const largest = max ?? Math.max(...data.map((item) => item.value), 1);

  return (
    <div className="chart">
      <h4>{title}</h4>
      <ul className="bar-list">
        {data.map((item) => (
          <li key={item.name}>
            <span>{item.name}</span>
            <span className="bar-value">{format(item.value)}</span>
            <div className="bar-track">
              <div style={{ width: `${(item.value / largest) * 100}%` }} />
            </div>
          </li>
        ))}
      </ul>
    </div>
  );
}

function toKey(date) {
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${date.getFullYear()}-${month}-${day}`;
}

function level(count) {
  if (!count) return 0;
  if (count <= 2) return 1;
  if (count <= 5) return 2;
  if (count <= 9) return 3;
  return 4;
}

// Um quadrado por dia; cada coluna é uma semana, a começar na segunda-feira
export function Heatmap({ year, days }) {
  const [selected, setSelected] = useState(null);

  const cells = [];
  const months = [];
  const date = new Date(year, 0, 1);
  const offset = (date.getDay() + 6) % 7;

  while (date.getFullYear() === year) {
    const index = offset + cells.length;
    const column = Math.floor(index / 7) + 1;

    if (date.getDate() === 1) {
      months.push({ column, label: monthFormat.format(date) });
    }
    cells.push({
      key: toKey(date),
      label: dayFormat.format(date),
      column,
      row: (index % 7) + 2,
      count: days[toKey(date)] ?? 0,
    });
    date.setDate(date.getDate() + 1);
  }

  return (
    <figure className="heatmap">
      <div className="heatmap-scroll">
        <div
          className="heatmap-grid"
          role="img"
          aria-label={`Capítulos lidos por dia em ${year}`}
          onPointerLeave={() => setSelected(null)}
        >
          {months.map((month) => (
            <span
              key={month.label}
              style={{ gridColumn: `${month.column} / span 4`, gridRow: 1 }}
            >
              {month.label}
            </span>
          ))}
          {cells.map((cell) => (
            <i
              key={cell.key}
              className={`level-${level(cell.count)}`}
              style={{ gridColumn: cell.column, gridRow: cell.row }}
              onPointerEnter={() => setSelected(cell)}
              onClick={() => setSelected(cell)}
            />
          ))}
        </div>
      </div>

      <figcaption>
        <span>
          {selected
            ? `${selected.label}: ${plural(selected.count, 'capítulo', 'capítulos')}`
            : 'Aponta para um dia para veres quantos capítulos leste.'}
        </span>
        <span className="heatmap-legend" aria-hidden="true">
          Menos
          {[0, 1, 2, 3, 4].map((value) => (
            <i key={value} className={`level-${value}`} />
          ))}
          Mais
        </span>
      </figcaption>
    </figure>
  );
}
