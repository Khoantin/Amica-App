import { useEffect, useState, type FormEvent } from "react";
import { FirebaseError } from "firebase/app";
import { httpsCallable } from "firebase/functions";
import { functions } from "../lib/firebase";
import "./EmergencyGuidesPage.css";

const audiences = { user: "Users", support: "Support", both: "Users and support" };
type Audience = keyof typeof audiences;

type GuideContent = {
  title: string;
  summary: string;
  audience: Audience;
  steps: string[];
  practiceScenario: string;
};

type Guide = {
  id: string;
  revision: number;
  draft: GuideContent;
  published: GuideContent | null;
  isPublished: boolean;
  hasUnpublishedChanges: boolean;
  updatedAtMillis: number | null;
  lastReviewedAtMillis: number | null;
};

type GuideAction = { guideId: string; expectedRevision: number } & (
  | { action: "save"; fields: GuideContent }
  | { action: "publish"; reviewConfirmed: true }
  | { action: "withdraw" }
);

const listGuides = httpsCallable<{ mode: "admin" }, { guides: Guide[] }>(
  functions, "listEmergencyGuides"
);
const manageGuide = httpsCallable<
  GuideAction,
  { saved: true; guideId: string; revision: number; action: GuideAction["action"] }
>(functions, "manageEmergencyGuide");

const emptyDraft: GuideContent = {
  title: "", summary: "", audience: "both", steps: [], practiceScenario: "",
};
const dateFormat = new Intl.DateTimeFormat(undefined, { dateStyle: "medium" });

function guideError(error: unknown, fallback: string) {
  if (!(error instanceof FirebaseError)) return fallback;
  switch (error.code) {
    case "functions/unauthenticated":
      return "Sign in again to manage emergency guides.";
    case "functions/permission-denied":
      return "An active administrator account is required.";
    case "functions/invalid-argument":
    case "functions/failed-precondition":
    case "functions/not-found":
    case "functions/resource-exhausted":
      return error.message || fallback;
    default:
      return fallback;
  }
}

function validate(content: GuideContent, publishing = false) {
  if (!content.title.trim() || content.title.trim().length > 120) {
    return "Enter a title of up to 120 characters.";
  }
  if (!Object.hasOwn(audiences, content.audience)) return "Select an audience.";
  if (content.summary.trim().length > 1000 || (publishing && !content.summary.trim())) {
    return publishing ? "A summary of up to 1,000 characters is required to publish." : "Use up to 1,000 characters for the summary.";
  }
  if (content.steps.length > 12 || content.steps.some((step) => !step.trim() || step.trim().length > 1000)) {
    return "Include up to 12 steps with 1 to 1,000 characters each. Remove any empty steps.";
  }
  if (publishing && !content.steps.length) return "Add at least one step before publishing.";
  if (content.practiceScenario.trim().length > 2000 || (publishing && !content.practiceScenario.trim())) {
    return publishing ? "A fictional practice scenario of up to 2,000 characters is required to publish." : "Use up to 2,000 characters for the fictional practice scenario.";
  }
  return "";
}

export default function EmergencyGuidesPage() {
  const [guides, setGuides] = useState<Guide[]>([]);
  const [selection, setSelection] = useState<{ id: string; isNew: boolean } | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [refresh, setRefresh] = useState(0);
  const [notice, setNotice] = useState("");

  useEffect(() => {
    let current = true;
    listGuides({ mode: "admin" }).then(
      ({ data }) => {
        if (!current) return;
        setGuides(data.guides);
        setLoading(false);
      },
      (failure: unknown) => {
        if (!current) return;
        setError(guideError(failure, "Unable to load emergency guides. Try again."));
        setLoading(false);
      }
    );
    return () => { current = false; };
  }, [refresh]);

  function reload() {
    setLoading(true);
    setError("");
    setRefresh((value) => value + 1);
  }

  const guide = guides.find(({ id }) => id === selection?.id);

  return (
    <main className="admin-page emergency-guides">
      <div className="admin-page-heading eg-library-heading">
        <div>
          <h2>Guide library</h2>
          <p>Write, review, and publish emergency guidance for users and support accounts.</p>
        </div>
        {!loading && !error && !selection && guides.length < 100 && (
          <button className="admin-primary eg-new-guide" type="button" onClick={() => {
            setNotice("");
            setSelection({ id: crypto.randomUUID(), isNew: true });
          }}>New guide</button>
        )}
      </div>
      {!loading && !error && !selection && guides.length === 100 && (
        <p className="eg-notice" role="status">The library has reached the 100 guides the backend can load.</p>
      )}
      {notice && <p className="eg-notice" role="status">{notice}</p>}
      {loading ? (
        <p className="eg-panel" role="status">Loading guides…</p>
      ) : error ? (
        <div className="eg-panel eg-stack">
          <p className="eg-error" role="alert">{error}</p>
          <div><button type="button" onClick={reload}>Try again</button></div>
        </div>
      ) : selection && (selection.isNew || guide) ? (
        <GuideEditor
          key={selection.id}
          id={selection.id}
          guide={selection.isNew ? undefined : guide}
          onBack={() => { setSelection(null); setNotice(""); }}
          onReload={() => {
            if (selection.isNew) setSelection(null);
            reload();
          }}
          onSuccess={(action) => {
            setSelection({ id: selection.id, isNew: false });
            setNotice({
              save: "Draft saved.",
              publish: "Guide published.",
              withdraw: "Guide withdrawn. Its draft is still available.",
            }[action]);
            reload();
          }}
        />
      ) : (
        <>
          {selection && (
            <div className="eg-panel eg-row">
              <p role="status">This guide is no longer in the library.</p>
              <button type="button" onClick={() => setSelection(null)}>Back to library</button>
            </div>
          )}
          {guides.length === 0 ? (
            <p className="eg-panel" role="status">No emergency guides yet.</p>
          ) : (
            <ul className="eg-list">
              {guides.map((item) => (
                <li className="eg-panel eg-library-item" key={item.id}>
                  <div className="eg-card">
                    <h3>{item.draft.title}</h3>
                    <div className="eg-badges">
                      <span className={item.isPublished ? "eg-published" : "eg-draft"}>
                        {item.isPublished ? "Published" : "Draft only"}
                      </span>
                      {item.isPublished && item.hasUnpublishedChanges && (
                        <span className="eg-draft">Unpublished changes</span>
                      )}
                    </div>
                    <div className="eg-card-meta">
                      <p>Draft audience: {audiences[item.draft.audience]}</p>
                      {item.updatedAtMillis !== null && (
                        <p>Updated <time dateTime={new Date(item.updatedAtMillis).toISOString()}>
                          {dateFormat.format(item.updatedAtMillis)}
                        </time></p>
                      )}
                    </div>
                  </div>
                  <button type="button" aria-label={`Open guide: ${item.draft.title}`} onClick={() => {
                    setNotice("");
                    setSelection({ id: item.id, isNew: false });
                  }}>Open guide</button>
                </li>
              ))}
            </ul>
          )}
        </>
      )}
    </main>
  );
}

function GuidePreview({ title, content, reviewed, expanded = false }: {
  title: string;
  content: GuideContent;
  reviewed?: number | null;
  expanded?: boolean;
}) {
  return (
    <details className="eg-panel" open={expanded}>
      <summary>{title}</summary>
      <div className="eg-stack eg-preview">
        <h3>{content.title}</h3>
        <p>Audience: {audiences[content.audience]}</p>
        {reviewed != null && <p>Last reviewed {dateFormat.format(reviewed)}</p>}
        {content.summary && <p>{content.summary}</p>}
        {content.steps.length > 0 && (
          <ol>{content.steps.map((step, index) => <li key={index}>{step}</li>)}</ol>
        )}
        {content.practiceScenario && (
          <>
            <h4>Fictional practice scenario</h4>
            <p>{content.practiceScenario}</p>
          </>
        )}
      </div>
    </details>
  );
}

function GuideEditor({ id, guide, onBack, onReload, onSuccess }: {
  id: string;
  guide?: Guide;
  onBack: () => void;
  onReload: () => void;
  onSuccess: (action: GuideAction["action"]) => void;
}) {
  const initial = guide?.draft ?? emptyDraft;
  const [draft, setDraft] = useState(initial);
  const [pending, setPending] = useState<GuideAction["action"] | null>(null);
  const [confirm, setConfirm] = useState<"publish" | "withdraw" | null>(null);
  const [error, setError] = useState("");
  const [conflict, setConflict] = useState(false);
  const dirty = draft.title !== initial.title || draft.summary !== initial.summary ||
    draft.audience !== initial.audience || draft.practiceScenario !== initial.practiceScenario ||
    draft.steps.length !== initial.steps.length ||
    draft.steps.some((step, index) => step !== initial.steps[index]);
  const busy = pending !== null;

  async function run(request: GuideAction) {
    if (busy || conflict) return;
    setPending(request.action);
    setError("");
    try {
      await manageGuide(request);
      onSuccess(request.action);
    } catch (failure) {
      setError(guideError(failure, "Firebase did not confirm the change. Check the guide before retrying."));
      if (failure instanceof FirebaseError &&
        ["functions/failed-precondition", "functions/not-found"].includes(failure.code)) {
        setConflict(true);
      }
      setConfirm(null);
    } finally {
      setPending(null);
    }
  }

  function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (confirm || busy || conflict || (guide && !dirty)) return;
    const validationError = validate(draft);
    if (validationError) {
      setError(validationError);
      return;
    }
    void run({ action: "save", guideId: id, expectedRevision: guide?.revision ?? 0, fields: draft });
  }

  return (
    <div className="eg-stack eg-editor">
      <div><button type="button" onClick={() => {
        if (!dirty || window.confirm("Discard unsaved changes and return to the library?")) onBack();
      }} disabled={busy}>Back to library</button></div>
      <form className="eg-panel eg-stack" onSubmit={save} aria-labelledby="eg-editor-title">
        <h3 id="eg-editor-title">{guide ? "Edit draft" : "New guide draft"}</h3>
        <fieldset className="eg-fields eg-stack" disabled={busy || confirm !== null}>
          <legend>Guide content</legend>
          <div className="eg-grid">
            <label>Title (required)
              <input required maxLength={120} value={draft.title} onChange={(e) => setDraft({ ...draft, title: e.target.value })} />
            </label>
            <label>Audience
              <select value={draft.audience} onChange={(e) => setDraft({ ...draft, audience: e.target.value as Audience })}>
                {Object.entries(audiences).map(([value, label]) => <option value={value} key={value}>{label}</option>)}
              </select>
            </label>
          </div>
          <label>Summary (required to publish)
            <textarea rows={3} maxLength={1000} value={draft.summary} onChange={(e) => setDraft({ ...draft, summary: e.target.value })} />
          </label>
          <fieldset className="eg-fields eg-stack">
            <legend>Steps · {draft.steps.length} of 12</legend>
            {draft.steps.map((step, index) => (
              <div className="eg-step" key={index}>
                <label>Step {index + 1}
                  <textarea required rows={2} maxLength={1000} value={step} onChange={(e) => {
                    const steps = [...draft.steps];
                    steps[index] = e.target.value;
                    setDraft({ ...draft, steps });
                  }} />
                </label>
                <button type="button" aria-label={`Remove step ${index + 1}`} onClick={() => setDraft({
                  ...draft, steps: draft.steps.filter((_, position) => position !== index),
                })}>Remove</button>
              </div>
            ))}
            <div><button type="button" disabled={draft.steps.length >= 12} onClick={() => setDraft({
              ...draft, steps: [...draft.steps, ""],
            })}>Add step</button></div>
          </fieldset>
          <label>Fictional practice scenario (required to publish)
            <textarea rows={3} maxLength={2000} value={draft.practiceScenario} onChange={(e) => setDraft({ ...draft, practiceScenario: e.target.value })} />
          </label>
        </fieldset>
        <div className="eg-actions">
          <button className="admin-primary" type="submit" disabled={busy || conflict || confirm !== null || Boolean(guide && !dirty)}>
            {pending === "save" ? "Saving…" : "Save draft"}
          </button>
          {dirty && guide && !conflict && (
            <button type="button" disabled={busy} onClick={() => {
              if (window.confirm("Discard your unsaved guide changes?")) {
                setDraft(initial);
                setError("");
              }
            }}>
              Discard unsaved edits
            </button>
          )}
        </div>
      </form>

      {error && <p className="eg-error" role="alert">{error}</p>}
      {guide && <GuidePreview title="Saved draft preview" content={guide.draft} />}
      {guide?.published && (
        <GuidePreview title="Current published copy" content={guide.published} reviewed={guide.lastReviewedAtMillis} />
      )}

      {conflict ? (
        <div className="eg-panel eg-row">
          <p>Reloading discards local edits. Copy anything you want to keep first.</p>
          <button type="button" onClick={onReload}>Reload guides</button>
        </div>
      ) : guide && (
        <div className="eg-panel eg-stack">
          <h3>Publication</h3>
          {confirm ? (
            <>
              {confirm === "publish" ? (
                <>
                  <p>Review the saved revision below before publishing it for {audiences[guide.draft.audience].toLowerCase()}.</p>
                  <GuidePreview title="Review content to publish" content={guide.draft} expanded />
                </>
              ) : <p>Withdraw “{guide.published?.title ?? guide.draft.title}” from readers? The saved draft will remain available.</p>}
              <div className="eg-actions">
                <button type="button" className="admin-primary" disabled={busy} onClick={() => {
                  const target = { guideId: id, expectedRevision: guide.revision };
                  void run(confirm === "publish"
                    ? { ...target, action: "publish", reviewConfirmed: true }
                    : { ...target, action: "withdraw" });
                }}>
                  {busy ? "Applying…" : confirm === "publish" ? "Confirm review and publish" : "Confirm withdrawal"}
                </button>
                <button type="button" disabled={busy} onClick={() => setConfirm(null)}>Cancel</button>
              </div>
            </>
          ) : (
            <>
              {dirty && <p>Save or discard your edits before changing publication.</p>}
              <div className="eg-actions">
                <button type="button" className="admin-primary" disabled={dirty || busy} onClick={() => {
                  const validationError = validate(guide.draft, true);
                  setError(validationError);
                  if (!validationError) setConfirm("publish");
                }}>{guide.isPublished ? "Review and republish" : "Review and publish"}</button>
                {guide.isPublished && (
                  <button type="button" disabled={dirty || busy} onClick={() => {
                    setError("");
                    setConfirm("withdraw");
                  }}>Withdraw guide</button>
                )}
              </div>
            </>
          )}
        </div>
      )}
    </div>
  );
}
