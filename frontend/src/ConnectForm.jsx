import { useState } from 'react';
import { connectToComputer } from './api';

function ConnectForm({ initialAddress, onConnected }) {
  // null enquanto não for escrito nada: a sugestão pode chegar mais tarde
  const [typed, setTyped] = useState(null);
  const address = typed ?? initialAddress ?? '';
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  async function handleSubmit(event) {
    event.preventDefault();
    setError('');
    setBusy(true);

    try {
      await connectToComputer(address, password);
      setPassword('');
      await onConnected();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <form className="login-form" onSubmit={handleSubmit}>
      <label htmlFor="address">Endereço do computador</label>
      <input
        id="address"
        className="field"
        inputMode="url"
        autoCapitalize="none"
        autoComplete="off"
        placeholder="192.168.1.10:8081"
        required
        value={address}
        onChange={(event) => setTyped(event.target.value)}
      />
      <label htmlFor="password">Palavra-passe do MangaHub</label>
      <input
        id="password"
        type="password"
        className="field"
        autoComplete="current-password"
        required
        minLength={6}
        value={password}
        onChange={(event) => setPassword(event.target.value)}
      />
      <button type="submit" className="primary-button" disabled={busy}>
        {busy ? 'A ligar…' : 'Ligar'}
      </button>
      {error && (
        <p className="error-message" role="alert">
          {error}
        </p>
      )}
    </form>
  );
}

export default ConnectForm;
