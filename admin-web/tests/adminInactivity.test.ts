import assert from "node:assert/strict";
import { test } from "node:test";
import { ADMIN_IDLE_TIMEOUT_MS, watchAdminInactivity } from "../src/lib/adminInactivity.ts";

function dispatch(target: EventTarget, type: string, trusted = true) {
  const event = new Event(type);
  if (trusted) Object.defineProperty(event, "isTrusted", { value: true });
  target.dispatchEvent(event);
}

test("expires once after 15 minutes without trusted activity", (t) => {
  t.mock.timers.enable({ apis: ["setTimeout", "Date"], now: 0 });
  const target = new EventTarget();
  const expire = t.mock.fn();
  watchAdminInactivity(target, expire);

  t.mock.timers.tick(ADMIN_IDLE_TIMEOUT_MS - 1);
  dispatch(target, "keydown", false);
  dispatch(target, "scroll");
  dispatch(target, "visibilitychange");
  assert.equal(expire.mock.callCount(), 0);
  t.mock.timers.tick(1);
  dispatch(target, "pointerdown");
  t.mock.timers.tick(ADMIN_IDLE_TIMEOUT_MS);
  assert.equal(expire.mock.callCount(), 1);
});

test("pointer, key, touch, and wheel activity each restart the timeout", (t) => {
  t.mock.timers.enable({ apis: ["setTimeout", "Date"], now: 0 });
  const target = new EventTarget();
  const expire = t.mock.fn();
  watchAdminInactivity(target, expire);

  for (const event of ["pointermove", "pointerdown", "keydown", "touchstart", "wheel"]) {
    t.mock.timers.tick(ADMIN_IDLE_TIMEOUT_MS - 1);
    dispatch(target, event);
    assert.equal(expire.mock.callCount(), 0);
  }
  t.mock.timers.tick(ADMIN_IDLE_TIMEOUT_MS);
  assert.equal(expire.mock.callCount(), 1);
});

test("activity after resuming a suspended tab cannot extend an expired session", (t) => {
  t.mock.timers.enable({ apis: ["setTimeout", "Date"], now: 0 });
  const target = new EventTarget();
  const expire = t.mock.fn();
  watchAdminInactivity(target, expire);

  t.mock.timers.setTime(ADMIN_IDLE_TIMEOUT_MS + 1);
  dispatch(target, "keydown");
  assert.equal(expire.mock.callCount(), 1);
});

test("cleanup removes all listeners and cancels the timer", (t) => {
  t.mock.timers.enable({ apis: ["setTimeout", "Date"], now: 0 });
  const target = new EventTarget();
  const add = t.mock.method(target, "addEventListener");
  const remove = t.mock.method(target, "removeEventListener");
  const expire = t.mock.fn();
  const stop = watchAdminInactivity(target, expire);

  stop();
  stop();
  assert.deepEqual(remove.mock.calls.map(({ arguments: args }) => args),
    add.mock.calls.map(({ arguments: args }) => args));
  dispatch(target, "keydown");
  t.mock.timers.tick(ADMIN_IDLE_TIMEOUT_MS);
  assert.equal(expire.mock.callCount(), 0);
});
