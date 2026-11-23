import { useEffect, useState, type ChangeEvent, type FormEvent } from "react";
import { FirebaseError } from "firebase/app";
import { httpsCallable } from "firebase/functions";
import { functions } from "../lib/firebase";
import "./RegionalResourcesPage.css";

type RegionId = "CA-AB" | "CA-BC";

const regions: Record<RegionId, string> = {
  "CA-AB": "Alberta",
  "CA-BC": "British Columbia",
};

const categories = {
  GENERAL: "General",
  HOUSING: "Housing",
  CONVERSATION: "Conversation",
  ESSENTIALS: "Essentials",
};

const contactMethods = {
  PHONE: "Phone",
  TEXT: "Text",
  IN_PERSON: "In person",
  WEBSITE: "Website",
};

const textFields = [
  { key: "name", label: "Name", maxLength: 200, required: true, type: "text" },
  { key: "summary", label: "Description", maxLength: 2000, required: true, type: "textarea" },
  { key: "exampleProcess", label: "Example process", maxLength: 4000, required: true, type: "textarea" },
  { key: "websiteUrl", label: "Website URL", maxLength: 2000, required: false, type: "url" },
  { key: "phoneNumber", label: "Phone number", maxLength: 60, required: false, type: "tel" },
  { key: "hoursNote", label: "Hours note", maxLength: 500, required: false, type: "textarea" },
  { key: "lastReviewed", label: "Last reviewed", maxLength: 100, required: false, type: "text" },
] as const;

type Fields = Record<(typeof textFields)[number]["key"], string> & {
  need: string;
  contactMethods: string[];
};

type Resource = Fields & { id: string; version: string; isDemo: boolean };

const listResources = httpsCallable<
  { regionId: RegionId },
  { regionId: RegionId; resources: Resource[] }
>(functions, "listAdminRegionalResources");

const updateResource = httpsCallable<
  { regionId: RegionId; resourceId: string; expectedVersion: string; fields: Fields },
  { saved: boolean; regionId: RegionId; resourceId: string }
>(functions, "updateAdminRegionalResource");

const createResource = httpsCallable<
  { regionId: RegionId; fields: Fields },
  { created: boolean; regionId: RegionId; resourceId: string }
>(functions, "createAdminRegionalResource");

function validateResource(fields: Fields) {
  const missing = textFields.find(({ key, required }) => required && !fields[key].trim());
  if (missing) return `${missing.label} is required.`;
  if (!Object.hasOwn(categories, fields.need)) return "Choose a category.";
  if (fields.contactMethods.length === 0) return "Choose at least one contact method.";

  const website = fields.websiteUrl.trim();
  if (website) {
    let url: URL;
    try {
      url = new URL(website);
    } catch {
      return "Enter a valid HTTPS website URL.";
    }
    if (
      !/^https:\/\//i.test(website) || /[\s\\]/.test(website) ||
      !url.hostname || url.username || url.password || (url.port && url.port !== "443")
    ) {
      return "Enter an HTTPS website URL without login details or a custom port.";
    }
  }

  const phone = fields.phoneNumber.trim();
  if (phone && (!/^[+0-9() .-]+$/.test(phone) || !/^\+?[0-9]{3,15}$/.test(phone.replace(/[() .-]/g, "")))) {
    return "Enter a valid phone number with 3 to 15 digits.";
  }

  return "";
}

function describeError(error: unknown, fallback: string) {
  if (error instanceof FirebaseError) {
    switch (error.code) {
      case "functions/unauthenticated":
        return "Sign in again to manage regional resources.";
      case "functions/permission-denied":
        return "An active administrator account is required.";
      case "functions/invalid-argument":
      case "functions/failed-precondition":
      case "functions/not-found":
      case "functions/resource-exhausted":
        return error.message || fallback;
      case "functions/unavailable":
      case "functions/deadline-exceeded":
        return "Firebase did not respond in time. Please try again.";
    }
  }
  return fallback;
}

export default function RegionalResourcesPage() {
  const [regionId, setRegionId] = useState<RegionId>("CA-AB");
  const [editing, setEditing] = useState(false);

  return (
    <main className="regional-resources">
      <div className="rr-intro">
        <div>
          <h2>Published listings</h2>
          <p>Find, add, and update the resources available in each province.</p>
        </div>
        <label>
          Province
          <select
            value={regionId}
            disabled={editing}
            onChange={(event) => setRegionId(event.target.value as RegionId)}
          >
            {Object.entries(regions).map(([value, label]) =>
              <option key={value} value={value}>{label}</option>
            )}
          </select>
        </label>
      </div>
      <RegionListings key={regionId} regionId={regionId} onEditingChange={setEditing} />
    </main>
  );
}

function RegionListings({
  regionId,
  onEditingChange,
}: {
  regionId: RegionId;
  onEditingChange: (editing: boolean) => void;
}) {
  const [resources, setResources] = useState<Resource[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState("");
  const [revision, setRevision] = useState(0);
  const [search, setSearch] = useState("");
  const [category, setCategory] = useState("");
  const [selected, setSelected] = useState<Resource | "create" | null>(null);
  const [notice, setNotice] = useState("");

  useEffect(() => {
    let cancelled = false;

    async function load() {
      try {
        const result = await listResources({ regionId });
        if (!cancelled) setResources(result.data.resources);
      } catch (error) {
        if (!cancelled) {
          setLoadError(describeError(error, "Unable to load regional resources. Please try again."));
        }
      } finally {
        if (!cancelled) setLoading(false);
      }
    }

    void load();
    return () => { cancelled = true; };
  }, [regionId, revision]);

  function reload() {
    setLoading(true);
    setLoadError("");
    setRevision((current) => current + 1);
  }

  function select(resource: typeof selected) {
    setSelected(resource);
    onEditingChange(resource !== null);
  }

  const query = search.trim().toLowerCase();
  const visible = resources.filter((resource) =>
    (!category || resource.need === category) &&
    (resource.name.toLowerCase().includes(query) || resource.summary.toLowerCase().includes(query))
  );

  return (
    <>
      {notice && <p className="rr-notice" role="status">{notice}</p>}
      {selected ? (
        <ResourceEditor
          resource={selected === "create" ? null : selected}
          regionId={regionId}
          onCancel={() => select(null)}
          onReload={() => {
            select(null);
            reload();
          }}
          onSaved={() => {
            select(null);
            setNotice(selected === "create" ? "Resource published." : "Resource saved.");
            reload();
          }}
        />
      ) : (
        <>
          <div className="rr-list-actions">
            <button
              type="button"
              className="rr-primary"
              onClick={() => {
                setNotice("");
                select("create");
              }}
            >
              Add Resource
            </button>
          </div>
          <div className="rr-filters rr-panel">
            <label>
              Search resources
              <input
                type="search"
                placeholder="Search by name or description"
                value={search}
                onChange={(event) => setSearch(event.target.value)}
              />
            </label>
            <label>
              Category
              <select value={category} onChange={(event) => setCategory(event.target.value)}>
                <option value="">All categories</option>
                {Object.entries(categories).map(([value, label]) =>
                  <option key={value} value={value}>{label}</option>
                )}
              </select>
            </label>
          </div>
          {loading ? (
            <p className="rr-panel" role="status">Loading resources…</p>
          ) : loadError ? (
            <div className="rr-panel">
              <p className="rr-error" role="alert">{loadError}</p>
              <button type="button" onClick={reload}>Try again</button>
            </div>
          ) : visible.length === 0 ? (
            <p className="rr-panel" role="status">
              {resources.length === 0 ? "No published resources in this province." : "No resources match your search and filters."}
            </p>
          ) : (
            <>
              <p className="rr-count" role="status">{visible.length} of {resources.length} resources</p>
              <ul className="rr-list">
                {visible.map((resource) => (
                  <li className="rr-panel rr-card" key={resource.id}>
                    <div className="rr-card-body">
                      <div className="rr-tags">
                        <span>
                          {Object.hasOwn(categories, resource.need)
                            ? categories[resource.need as keyof typeof categories]
                            : "Uncategorized"}
                        </span>
                        {resource.isDemo && <span className="rr-demo">DEMO</span>}
                      </div>
                      <h3>{resource.name || "Unnamed resource"}</h3>
                      {resource.summary && <p>{resource.summary}</p>}
                    </div>
                    <button
                      type="button"
                      aria-label={`Edit ${resource.name || "unnamed resource"}`}
                      onClick={() => {
                        setNotice("");
                        select(resource);
                      }}
                    >
                      Edit
                    </button>
                  </li>
                ))}
              </ul>
            </>
          )}
        </>
      )}
    </>
  );
}

function ResourceEditor({
  resource,
  regionId,
  onCancel,
  onReload,
  onSaved,
}: {
  resource: Resource | null;
  regionId: RegionId;
  onCancel: () => void;
  onReload: () => void;
  onSaved: () => void;
}) {
  const [fields, setFields] = useState<Fields>(() => ({
    name: resource?.name ?? "",
    need: resource && Object.hasOwn(categories, resource.need) ? resource.need : "",
    summary: resource?.summary ?? "",
    exampleProcess: resource?.exampleProcess ?? "",
    contactMethods: Object.keys(contactMethods).filter((method) => resource?.contactMethods.includes(method)),
    websiteUrl: resource?.websiteUrl ?? "",
    phoneNumber: resource?.phoneNumber ?? "",
    hoursNote: resource?.hoursNote ?? "",
    lastReviewed: resource?.lastReviewed ?? "",
  }));
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [reloadRequired, setReloadRequired] = useState(false);
  const [confirming, setConfirming] = useState(false);

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (saving || reloadRequired || confirming) return;

    const validationError = validateResource(fields);
    setError(validationError);
    if (validationError) return;

    if (!resource) {
      setConfirming(true);
      return;
    }

    void save();
  }

  async function save() {
    if (saving) return;
    setSaving(true);
    try {
      if (resource) {
        await updateResource({
          regionId,
          resourceId: resource.id,
          expectedVersion: resource.version,
          fields,
        });
      } else {
        await createResource({ regionId, fields });
      }
      onSaved();
    } catch (failure) {
      setError(describeError(failure, resource
        ? "Unable to save this resource. Please try again."
        : "Unable to publish this resource."));
      setConfirming(false);
      if (resource && failure instanceof FirebaseError &&
        ["functions/failed-precondition", "functions/not-found"].includes(failure.code)) {
        setReloadRequired(true);
      }
    } finally {
      setSaving(false);
    }
  }

  return (
    <form className="rr-panel rr-editor" onSubmit={submit} aria-labelledby="rr-editor-title">
      <div className="rr-intro">
        <h3 id="rr-editor-title">{resource ? `Edit ${resource.name || "resource"}` : "Add Resource"}</h3>
        {resource?.isDemo && <span className="rr-demo">DEMO</span>}
      </div>
      <fieldset className="rr-fields" disabled={saving || confirming}>
        <legend className="rr-sr-only">Resource details</legend>
        <label>
          Category (required)
          <select required value={fields.need} onChange={(event) => setFields({ ...fields, need: event.target.value })}>
            <option value="" disabled>Choose a category</option>
            {Object.entries(categories).map(([value, label]) =>
              <option key={value} value={value}>{label}</option>
            )}
          </select>
        </label>
        {textFields.map(({ key, label, maxLength, required, type }) => {
          const inputProps = {
            value: fields[key],
            maxLength,
            required,
            onChange: (event: ChangeEvent<HTMLInputElement | HTMLTextAreaElement>) =>
              setFields({ ...fields, [key]: event.target.value }),
          };

          return (
            <label className={type === "textarea" ? "rr-wide" : undefined} key={key}>
              {label}{required ? " (required)" : ""}
              {type === "textarea" ? <textarea {...inputProps} rows={3} /> : <input {...inputProps} type={type} />}
            </label>
          );
        })}
        <fieldset className="rr-methods rr-wide">
          <legend>Contact methods (choose at least one)</legend>
          {Object.entries(contactMethods).map(([value, label]) => (
            <label key={value}>
              <input
                type="checkbox"
                checked={fields.contactMethods.includes(value)}
                onChange={(event) => setFields({
                  ...fields,
                  contactMethods: event.target.checked
                    ? [...fields.contactMethods, value]
                    : fields.contactMethods.filter((method) => method !== value),
                })}
              />
              {label}
            </label>
          ))}
        </fieldset>
      </fieldset>
      {error && (
        <div className="rr-error" role="alert">
          <p>{error}</p>
          {reloadRequired && <p>Copy any changes you want to keep before reloading. Reloading discards this draft.</p>}
        </div>
      )}
      {confirming && (
        <p className="rr-confirmation" id="rr-confirmation" role="status">
          Publish <strong>{fields.name.trim()}</strong> in {regions[regionId]}? It will be visible immediately.
        </p>
      )}
      <div className="rr-actions">
        {reloadRequired ? (
          <button type="button" className="rr-primary" onClick={onReload}>Reload listings</button>
        ) : confirming ? (
          <button
            type="button"
            className="rr-primary"
            disabled={saving}
            aria-describedby="rr-confirmation"
            onClick={save}
          >
            {saving ? "Publishing…" : "Confirm and publish"}
          </button>
        ) : (
          <button type="submit" className="rr-primary" disabled={saving}>
            {saving ? "Saving…" : resource ? "Save changes" : "Review publication"}
          </button>
        )}
        {confirming ? (
          <button type="button" onClick={() => setConfirming(false)} disabled={saving}>Back to form</button>
        ) : !reloadRequired && (
          <button type="button" onClick={onCancel} disabled={saving}>Cancel</button>
        )}
      </div>
    </form>
  );
}
