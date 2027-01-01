import { useState } from 'react';
import { saveScore } from './api';

const SCORES = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10];

function ScorePicker({ mangaId, initialScore }) {
  const [score, setScore] = useState(initialScore);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  async function choose(value) {
    setSaving(true);
    setError('');

    try {
      await saveScore(mangaId, value);
      setScore(value);
    } catch (err) {
      setError(err.message);
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="score-picker">
      <span className="score-value">
        {score ? (
          <>
            <strong>{score}</strong> / 10
          </>
        ) : (
          'O teu score'
        )}
      </span>

      <div className="score-options">
        {SCORES.map((value) => (
          <button
            key={value}
            type="button"
            aria-label={`Dar score ${value}`}
            aria-pressed={value === score}
            className={value <= (score ?? 0) ? 'score-active' : undefined}
            disabled={saving}
            onClick={() => choose(value)}
          >
            {value}
          </button>
        ))}
      </div>

      {score && (
        <button
          type="button"
          className="link-button"
          disabled={saving}
          onClick={() => choose(null)}
        >
          Remover
        </button>
      )}

      {error && <p className="error-message">{error}</p>}
    </div>
  );
}

export default ScorePicker;
