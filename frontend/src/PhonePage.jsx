import { useState } from 'react';
import qrcode from 'qrcode-generator';
import {
  disablePhone,
  getPhone,
  getPhoneSync,
  setPhonePassword,
} from './api';
import { formatBytes, formatChapters, formatDateTime } from './format';
import { useLoad } from './useLoad';

const MIN_LENGTH = 6;

function QrCode({ text }) {
  const qr = qrcode(0, 'M');
  qr.addData(text);
  qr.make();

  const size = qr.getModuleCount();
  const modules = [];
  for (let row = 0; row < size; row += 1) {
    for (let column = 0; column < size; column += 1) {
      if (qr.isDark(row, column)) modules.push(`M${column} ${row}h1v1h-1z`);
    }
  }

  return (
    <svg
      className="qr-code"
      viewBox={`-3 -3 ${size + 6} ${size + 6}`}
      role="img"
      aria-label={`Código QR para ${text}`}
      shapeRendering="crispEdges"
    >
      <rect x="-3" y="-3" width="100%" height="100%" fill="#fff" />
      <path d={modules.join('')} fill="#000" />
    </svg>
  );
}

function PasswordForm({ label, onSave }) {
  const [password, setPassword] = useState('');

  return (
    <form
      className="password-form"
      onSubmit={(event) => {
        event.preventDefault();
        onSave(password);
        setPassword('');
      }}
    >
      <input
        type="password"
        className="field"
        autoComplete="new-password"
        aria-label="Palavra-passe nova"
        placeholder={`Pelo menos ${MIN_LENGTH} caracteres`}
        minLength={MIN_LENGTH}
        maxLength={100}
        required
        value={password}
        onChange={(event) => setPassword(event.target.value)}
      />
      <button type="submit" className="primary-button">
        {label}
      </button>
    </form>
  );
}

function PhonePage() {
  const initial = useLoad(getPhone);
  const sync = useLoad(getPhoneSync).data;
  const [changed, setChanged] = useState(null);
  const [error, setError] = useState('');
  const phone = changed ?? initial.data;

  async function apply(action) {
    setError('');
    try {
      setChanged(await action());
    } catch (err) {
      setError(err.message);
    }
  }

  const save = (password) => apply(() => setPhonePassword(password));

  return (
    <div className="page">
      <header className="header">
        <h2>Telemóvel</h2>
      </header>

      {(error || initial.error) && (
        <p className="error-message">{error || initial.error}</p>
      )}

      {phone && !phone.enabled && (
        <div className="phone-setup">
          <h3>Lê no telemóvel, em casa</h3>
          <p>
            Escolhe uma palavra-passe. Serve para que só tu abras a tua
            biblioteca a partir de outros aparelhos da rede de casa.
          </p>
          <PasswordForm label="Ativar" onSave={save} />
        </div>
      )}

      {phone?.enabled && !phone.url && (
        <p className="error-message">
          O computador não parece estar ligado à rede de casa.
        </p>
      )}

      {phone?.enabled && phone.url && (
        <div className="phone-ready">
          <QrCode text={`${phone.url}/#/telemovel`} />
          <div>
            <h3>Aponta a câmara para o código</h3>
            <p>
              Ou escreve este endereço no navegador do telemóvel:{' '}
              <strong>{phone.url}</strong>
            </p>
            <ul>
              <li>O telemóvel tem de estar no Wi-Fi de casa.</li>
              <li>O MangaHub tem de estar aberto no computador.</li>
            </ul>

            <h4>Ler com o computador desligado</h4>
            <p>
              Num Android, o mesmo código leva à instalação da app. Ela guarda
              os próximos capítulos de cada manga enquanto o MangaHub está
              aberto aqui.
            </p>
            {sync?.at && (
              <p>
                No telemóvel: <strong>{formatChapters(sync.saved)}</strong>{' '}
                ({formatBytes(sync.bytes)}), {formatDateTime(sync.at)}
                {sync.syncing && ', ainda a guardar'}
              </p>
            )}

            <h4>Mudar a palavra-passe</h4>
            <p>Os aparelhos que já entraram têm de iniciar sessão outra vez.</p>
            <PasswordForm label="Mudar" onSave={save} />

            <button
              type="button"
              className="link-button"
              onClick={() => apply(disablePhone)}
            >
              Desligar o acesso pelo telemóvel
            </button>
          </div>
        </div>
      )}
    </div>
  );
}

export default PhonePage;
