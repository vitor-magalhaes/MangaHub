const MB = 1024 * 1024;

const number = new Intl.NumberFormat('pt-PT', { maximumFractionDigits: 1 });
const dateTime = new Intl.DateTimeFormat('pt-PT', {
  dateStyle: 'medium',
  timeStyle: 'short',
});

export function formatBytes(bytes) {
  const megabytes = bytes / MB;
  return megabytes >= 1000
    ? `${number.format(megabytes / 1000)} GB`
    : `${Math.round(megabytes)} MB`;
}

export function formatDateTime(time) {
  return dateTime.format(new Date(time));
}

export function formatChapters(count) {
  return `${count} ${count === 1 ? 'capítulo' : 'capítulos'}`;
}
