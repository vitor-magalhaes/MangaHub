import Cover from './Cover';
import { groupByDay } from './days';

const MAX_CHAPTERS = 5;

const timeFormat = new Intl.DateTimeFormat('pt-PT', { timeStyle: 'short' });

function ActivityItem({ item, dimRead }) {
  const hidden = item.chapters.length - MAX_CHAPTERS;
  const href = `#/manga/${item.mangaId}`;

  return (
    <li className="activity">
      <a href={href} tabIndex={-1} aria-hidden="true">
        <div style={{ width: 76 }}>
          <Cover url={item.coverUrl} title={item.title} />
        </div>
      </a>

      <div className="activity-info">
        <a className="activity-title" href={href}>
          {item.title}
        </a>
        <p className="activity-time">
          {timeFormat.format(new Date(item.date))}
        </p>

        <ul className="chapter-chips">
          {item.chapters.slice(0, MAX_CHAPTERS).map((chapter) => (
            <li key={chapter.id}>
              <a
                className={
                  dimRead && chapter.read ? 'chapter-read' : undefined
                }
                href={`#/capitulo/${chapter.id}`}
              >
                {chapter.name}
              </a>
            </li>
          ))}
          {hidden > 0 && (
            <li>
              <a href={href}>+{hidden}</a>
            </li>
          )}
        </ul>
      </div>
    </li>
  );
}

// Lista de mangas com capítulos, separada por dias
function Activity({ items, dimRead = false }) {
  return groupByDay(items).map((day) => (
    <section className="day" key={day.key}>
      <h3>{day.label}</h3>
      <ul className="activity-list">
        {day.items.map((item) => (
          <ActivityItem
            key={item.mangaId}
            item={item}
            dimRead={dimRead}
          />
        ))}
      </ul>
    </section>
  ));
}

export default Activity;
