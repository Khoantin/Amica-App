import assert from "node:assert/strict";
import { test } from "node:test";
import { triggerSlices } from "../src/lib/emergencyTriggers.ts";

const summary = (...args: Parameters<typeof triggerSlices>) =>
  triggerSlices(...args).map(({ key, value, percentage }) => [key, value, percentage]);

test("shows all five triggers, with percentages of their sum", () => {
  assert.deepEqual(
    summary({ emergency_button: 20, voice_duress: 8, cover_gesture: 2, check_in_timer: 1, duress_passcode: 1 }, 32),
    [["emergency_button", 20, "62.5"], ["voice_duress", 8, "25.0"], ["cover_gesture", 2, "6.3"],
      ["check_in_timer", 1, "3.1"], ["duress_passcode", 1, "3.1"]],
  );
});

test("treats missing or invalid counts as 0", () => {
  const bad = { emergency_button: 4, voice_duress: NaN, cover_gesture: null } as never;
  assert.deepEqual(summary(bad, 4), [["emergency_button", 4, "100.0"], ["voice_duress", 0, "0.0"],
    ["cover_gesture", 0, "0.0"], ["check_in_timer", 0, "0.0"], ["duress_passcode", 0, "0.0"]]);
});

test("adds Other for events the five don't cover, so the totals match", () => {
  const slices = triggerSlices({ emergency_button: 20, voice_duress: 8 }, 31);
  assert.deepEqual(slices.at(-1), { key: "other", name: "Other", value: 3, percentage: "9.7" });
  assert.equal(slices.reduce((sum, { value }) => sum + value, 0), 31);
});

test("a trigger this page doesn't know counts as Other, once", () => {
  const counts = { emergency_button: 5, new_trigger: 2 } as never;
  assert.equal(triggerSlices(counts, 7).at(-1)?.value, 2);
  assert.equal(triggerSlices(counts, 0).at(-1)?.value, 2);
});

test("no Other when the total is lower than the counts", () => {
  assert.ok(!triggerSlices({ emergency_button: 3 }, 2).some(({ key }) => key === "other"));
});

test("no events means no slices", () => {
  assert.deepEqual(triggerSlices({}, 0), []);
  assert.deepEqual(triggerSlices(undefined, 0), []);
});
