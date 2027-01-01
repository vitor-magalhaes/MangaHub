import { hasAndroidApp } from './api';
import { useLoad } from './useLoad';

// Aberta no navegador do telemóvel: oferece a app Android
function InstallPage() {
  const available = useLoad(hasAndroidApp);
  const address = encodeURIComponent(window.location.origin);

  return (
    <div className="page">
      <header className="header">
        <h2>Ler sem o computador</h2>
      </header>

      {available.data === false && (
        <p>A app Android ainda não foi compilada neste computador.</p>
      )}
      {available.data && (
        <div className="phone-setup">
          <p>
            A app Android guarda os próximos capítulos no telemóvel, para os
            leres com o computador desligado.
          </p>
          <ol>
            <li>
              Descarrega a app e abre o ficheiro. O Android pede para
              autorizares a instalação a partir do navegador.
            </li>
            <li>Volta aqui e toca em «Ligar a app».</li>
          </ol>
          <div className="install-actions">
            <a className="primary-button" href="/MangaHub.apk" download>
              Descarregar a app
            </a>
            <a
              className="quiet-button"
              href={`mangahub://ligar?endereco=${address}`}
            >
              Ligar a app
            </a>
          </div>
        </div>
      )}
    </div>
  );
}

export default InstallPage;
