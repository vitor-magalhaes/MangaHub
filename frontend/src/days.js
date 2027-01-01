const dayFormat = new Intl.DateTimeFormat('pt-PT', {
  day: 'numeric',
  month: 'long',
  year: 'numeric',
});

export function dayKey(date) {
  return new Date(date).toDateString();
}

function dayLabel(key) {
  const yesterday = new Date();
  yesterday.setDate(yesterday.getDate() - 1);

  if (key === new Date().toDateString()) return 'Hoje';
  if (key === yesterday.toDateString()) return 'Ontem';
  return dayFormat.format(new Date(key));
}

// Agrupa por dia, mantendo a ordem em que os itens chegam
export function groupByDay(items) {
  const days = new Map();

  for (const item of items) {
    const key = dayKey(item.date);
    if (!days.has(key)) {
      days.set(key, { key, label: dayLabel(key), items: [] });
    }
    days.get(key).items.push(item);
  }

  return [...days.values()];
}
