// byTrigger from getAdminEmergencyStats. A count is missing until the function
// that returns it is deployed.
export type TriggerCounts = {
  emergency_button?: number;
  voice_duress?: number;
  cover_gesture?: number;
  check_in_timer?: number;
  duress_passcode?: number;
};

export type TriggerSlice = {
  key: keyof TriggerCounts | "other";
  name: string;
  value: number;
  percentage: string;
};

const TRIGGERS: { key: keyof TriggerCounts; name: string }[] = [
  { key: "emergency_button", name: "Emergency Button" },
  { key: "voice_duress", name: "Voice Duress" },
  { key: "cover_gesture", name: "Hidden trigger" },
  { key: "check_in_timer", name: "Check-in timer" },
  { key: "duress_passcode", name: "Duress passcode" },
];

function count(value: unknown) {
  return typeof value === "number" && Number.isFinite(value) && value > 0 ? value : 0;
}

// The known triggers, plus "Other" only when the 30-day total has events
// they don't cover. Empty when there are no events at all.
export function triggerSlices(byTrigger: TriggerCounts | undefined, total: number): TriggerSlice[] {
  const counts: Record<string, unknown> = byTrigger ?? {};
  const known = TRIGGERS.map(({ key, name }) => ({ key, name, value: count(counts[key]) }));
  const knownTotal = known.reduce((sum, { value }) => sum + value, 0);
  const unlisted = Object.entries(counts)
    .filter(([key]) => !TRIGGERS.some((trigger) => trigger.key === key))
    .reduce((sum, [, value]) => sum + count(value), 0);
  const other = Math.max(unlisted, count(total) - knownTotal);

  const slices: Omit<TriggerSlice, "percentage">[] =
    other > 0 ? [...known, { key: "other", name: "Other", value: other }] : known;
  const sum = slices.reduce((all, { value }) => all + value, 0);
  if (sum === 0) return [];
  return slices.map((slice) => ({ ...slice, percentage: ((slice.value / sum) * 100).toFixed(1) }));
}
