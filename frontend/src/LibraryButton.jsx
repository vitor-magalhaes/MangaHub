import { useState } from 'react';
import { saveInLibrary } from './api';
import { CheckIcon, PlusIcon } from './icons';

function LibraryButton({ mangaId, initialInLibrary }) {
  const [inLibrary, setInLibrary] = useState(initialInLibrary);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  async function toggle() {
    setSaving(true);
    setError('');

    try {
      await saveInLibrary(mangaId, !inLibrary);
      setInLibrary(!inLibrary);
    } catch (err) {
      setError(err.message);
    } finally {
      setSaving(false);
    }
  }

  return (
    <>
      <button
        type="button"
        className="quiet-button library-button"
        aria-pressed={inLibrary}
        title={inLibrary ? 'Remover da biblioteca' : undefined}
        disabled={saving}
        onClick={toggle}
      >
        {inLibrary ? <CheckIcon /> : <PlusIcon />}
        {inLibrary ? 'Na biblioteca' : 'Adicionar à biblioteca'}
      </button>
      {error && (
        <p className="error-message" role="alert">
          {error}
        </p>
      )}
    </>
  );
}

export default LibraryButton;
