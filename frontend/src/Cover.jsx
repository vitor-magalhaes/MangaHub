import { useState } from 'react';

// Mostra o título quando não há capa ou ela não carrega
function Cover({ url, title, children }) {
  const [failed, setFailed] = useState(false);

  return (
    <div className="cover">
      {url && !failed ? (
        <img
          src={url}
          alt={`Capa de ${title}`}
          loading="lazy"
          onError={() => setFailed(true)}
        />
      ) : (
        <span className="cover-fallback" aria-hidden="true">
          {title}
        </span>
      )}
      {children}
    </div>
  );
}

export default Cover;
