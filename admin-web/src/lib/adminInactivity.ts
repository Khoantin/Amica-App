export const ADMIN_IDLE_TIMEOUT_MS = 15 * 60 * 1000;

// Wheel, touch, keys, and pointer gestures cover user scrolling. A DOM scroll
// event alone can also come from programmatic scrolling or a layout update.
const activityEvents = ["pointerdown", "pointermove", "keydown", "touchstart", "wheel"];
const listenerOptions = { capture: true, passive: true };

export function watchAdminInactivity(target: EventTarget, onExpire: () => void) {
  let deadline = Date.now() + ADMIN_IDLE_TIMEOUT_MS;
  let timer: ReturnType<typeof setTimeout>;
  let stopped = false;

  function stop() {
    if (stopped) return;
    stopped = true;
    clearTimeout(timer);
    for (const event of activityEvents) {
      target.removeEventListener(event, recordActivity, listenerOptions);
    }
    target.removeEventListener("visibilitychange", checkDeadline, true);
  }

  function checkDeadline() {
    if (stopped) return;
    clearTimeout(timer);
    const remaining = deadline - Date.now();
    if (remaining <= 0) {
      stop();
      onExpire();
    } else {
      timer = setTimeout(checkDeadline, remaining);
    }
  }

  function recordActivity(event: Event) {
    if (stopped || !event.isTrusted) return;
    const now = Date.now();
    // A delayed timer must still expire when the browser resumes.
    if (now < deadline) deadline = now + ADMIN_IDLE_TIMEOUT_MS;
    checkDeadline();
  }

  for (const event of activityEvents) {
    target.addEventListener(event, recordActivity, listenerOptions);
  }
  target.addEventListener("visibilitychange", checkDeadline, true);
  checkDeadline();
  return stop;
}
