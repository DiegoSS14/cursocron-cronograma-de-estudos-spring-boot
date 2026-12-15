const integerFormatter = new Intl.NumberFormat("pt-BR", {
  maximumFractionDigits: 0,
});

const decimalFormatter = new Intl.NumberFormat("pt-BR", {
  minimumFractionDigits: 1,
  maximumFractionDigits: 1,
});

export function getLocalTimezone(): string {
  try {
    return (
      Intl.DateTimeFormat().resolvedOptions().timeZone || "America/Sao_Paulo"
    );
  } catch {
    return "America/Sao_Paulo";
  }
}

export function getLocalReferenceDate(date: Date = new Date()): string {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

export function formatIntegerPtBr(value: number | null | undefined): string {
  const safe = typeof value === "number" && Number.isFinite(value) ? value : 0;
  return integerFormatter.format(safe);
}

export function formatPercentPtBr(value: number | null | undefined): string {
  const safe = typeof value === "number" && Number.isFinite(value) ? value : 0;
  return `${decimalFormatter.format(safe)}%`;
}

export function formatTimeRange(
  startIso: string,
  endIso: string,
  timezone?: string
): { label: string; crossesMidnight: boolean } {
  const start = new Date(startIso);
  const end = new Date(endIso);
  const tz = timezone || getLocalTimezone();

  const timeFmt = new Intl.DateTimeFormat("pt-BR", {
    hour: "2-digit",
    minute: "2-digit",
    hour12: false,
    timeZone: tz,
  });

  const dateFmt = new Intl.DateTimeFormat("pt-BR", {
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    timeZone: tz,
  });

  const startTime = timeFmt.format(start);
  const endTime = timeFmt.format(end);
  const crossesMidnight = dateFmt.format(start) !== dateFmt.format(end);

  return {
    label: crossesMidnight
      ? `${startTime} – ${endTime} (+1 dia)`
      : `${startTime} – ${endTime}`,
    crossesMidnight,
  };
}

export function formatDatePtBr(
  isoDateOrTimestamp: string,
  timezone?: string
): string {
  const tz = timezone || getLocalTimezone();
  const isDateOnly = /^\d{4}-\d{2}-\d{2}$/.test(isoDateOrTimestamp);
  const date = isDateOnly
    ? new Date(`${isoDateOrTimestamp}T12:00:00Z`)
    : new Date(isoDateOrTimestamp);

  return new Intl.DateTimeFormat("pt-BR", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    timeZone: isDateOnly ? "UTC" : tz,
  }).format(date);
}
