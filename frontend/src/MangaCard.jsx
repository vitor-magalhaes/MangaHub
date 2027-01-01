import Cover from './Cover';

function MangaCard({ manga }) {
  return (
    <a className="manga-card" href={`#/manga/${manga.id}`}>
      <Cover url={manga.coverUrl} title={manga.title}>
        {manga.unreadCount > 0 && (
          <span
            className="unread-badge"
            title={`${manga.unreadCount} por ler`}
          >
            {manga.unreadCount}
          </span>
        )}
      </Cover>

      <h4>{manga.title}</h4>
      {manga.sourceName && <p>{manga.sourceName}</p>}
    </a>
  );
}

export default MangaCard;
