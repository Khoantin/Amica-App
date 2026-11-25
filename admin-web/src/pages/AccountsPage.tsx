
import { useEffect, useLayoutEffect, useMemo, useRef, useState } from "react";
import { FirebaseError } from "firebase/app";
import { httpsCallable } from "firebase/functions";
import { auth, functions } from "../lib/firebase";

type Account = {
  uid: string;
  displayName: string;
  email: string;
  role: string;
  accountStatus: string;
  createdAt: number | null;
  statusUpdatedAt: number | null;
  roleUpdatedAt: number | null;
};

type AccountsResponse = {
  accounts: Account[];
  nextCursor: string | null;
};

type AccountFilters = {
  role?: string;
  status?: string;
  cursor?: string;
};

type ActionType = "role" | "status";

type ActionResponse = {
  saved: boolean;
  changed?: boolean;
};

const listAccounts = httpsCallable<
  AccountFilters,
  AccountsResponse
>(functions, "listAdminAccounts");

const setAccountRole = httpsCallable<
  { targetUid: string; newRole: string; reason: string },
  ActionResponse
>(functions, "setAccountRole");

const setAccountStatus = httpsCallable<
  { targetUid: string; newStatus: string; reason: string },
  ActionResponse
>(functions, "setAccountStatus");

function accountError(error: unknown, fallback: string) {
  return error instanceof FirebaseError && error.message ? error.message : fallback;
}

function AccountStatus({ status }: { status: Account["accountStatus"] }) {
  return (
    <span className="admin-account-status" data-active={status === "active"}>
      {status || "Unknown"}
    </span>
  );
}

function ManageAccountButton({ account, onManage }: {
  account: Account;
  onManage: (account: Account) => void;
}) {
  const isSelf = account.uid === auth.currentUser?.uid;
  return (
    <button
      type="button"
      disabled={isSelf}
      aria-label={isSelf ? "Your account" : `Manage ${account.displayName || account.email || "unnamed account"}`}
      onClick={() => onManage(account)}
    >
      {isSelf ? "Your account" : "Manage"}
    </button>
  );
}

export default function AccountsPage() {
  const [accounts, setAccounts] = useState<Account[]>([]);
  const [search, setSearch] = useState("");
  const [role, setRole] = useState("");
  const [status, setStatus] = useState("");
  const [nextCursor, setNextCursor] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [attempt, setAttempt] = useState(0);
  const [loadingMore, setLoadingMore] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");

  const [selected, setSelected] = useState<Account | null>(null);
  const [actionType, setActionType] = useState<ActionType>("status");
  const [newValue, setNewValue] = useState("");
  const [reason, setReason] = useState("");

  // Prevent old requests from overwriting newer results.
  const requests = useRef({ id: 0 });
  const busy = useRef(false);
  const dialog = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const tracker = requests.current;
    const id = ++tracker.id;

    async function load() {
      try {
        const result = await listAccounts({
          ...(role ? { role } : {}),
          ...(status ? { status } : {}),
        });

        if (id === tracker.id) {
          setAccounts(result.data.accounts);
          setNextCursor(result.data.nextCursor);
        }
      } catch (err) {
        if (id === tracker.id) {
          setError(accountError(err, "Unable to load accounts."));
        }
      } finally {
        if (id === tracker.id) {
          setLoading(false);
        }
      }
    }

    void load();

    return () => {
      tracker.id++;
    };
  }, [role, status, attempt]);

  useLayoutEffect(() => {
    if (selected && !dialog.current?.open) dialog.current?.showModal();
  }, [selected]);

  function resetResults() {
    requests.current.id++;
    setLoading(true);
    setAccounts([]);
    setNextCursor(null);
    setError("");
  }

  function changeFilters(nextRole: string, nextStatus: string) {
    if (nextRole === role && nextStatus === status) return;
    resetResults();
    setRole(nextRole);
    setStatus(nextStatus);
  }

  const filteredAccounts = useMemo(() => {
    const query = search.trim().toLowerCase();

    return accounts.filter(
      (account) =>
        account.displayName.toLowerCase().includes(query) ||
        account.email.toLowerCase().includes(query)
    );
  }, [accounts, search]);

  async function loadMore() {
    if (!nextCursor || loading || busy.current) return;

    busy.current = true;
    const id = requests.current.id;
    setLoadingMore(true);
    setError("");

    try {
      const result = await listAccounts({
        ...(role ? { role } : {}),
        ...(status ? { status } : {}),
        cursor: nextCursor,
      });

      if (id === requests.current.id) {
        setAccounts((previous) => [
          ...previous,
          ...result.data.accounts,
        ]);
        setNextCursor(result.data.nextCursor);
      }
    } catch (err) {
      if (id === requests.current.id) {
        setError(accountError(err, "Unable to load more accounts."));
      }
    } finally {
      busy.current = false;
      setLoadingMore(false);
    }
  }

  function openManage(account: Account) {
    if (account.uid === auth.currentUser?.uid) return;

    setSelected(account);
    setActionType("status");
    setNewValue("");
    setReason("");
    setError("");
    setMessage("");
  }

  function closeManage() {
    if (saving) return;
    dialog.current?.close();
    setSelected(null);
    setNewValue("");
    setReason("");
  }

  function changeAction(type: ActionType) {
    setActionType(type);
    setNewValue("");
    setReason("");
  }

  async function refreshAccounts() {
    resetResults();
    const id = requests.current.id;

    try {
      const result = await listAccounts({
        ...(role ? { role } : {}),
        ...(status ? { status } : {}),
      });

      if (id === requests.current.id) {
        setAccounts(result.data.accounts);
        setNextCursor(result.data.nextCursor);
      }
    } catch (err) {
      if (id === requests.current.id) {
        setError(accountError(err, "Change saved, but refreshing accounts failed."));
      }
    } finally {
      if (id === requests.current.id) {
        setLoading(false);
      }
    }
  }

  async function confirmChange() {
    if (!selected || saving) return;
    if (selected.uid === auth.currentUser?.uid) return;

    const cleanReason = reason.trim();
    if (
      !newValue ||
      cleanReason.length < 5 ||
      cleanReason.length > 500
    ) {
      setError("Select a value and enter a reason of 5–500 characters.");
      return;
    }

    const currentValue =
      actionType === "role"
        ? selected.role
        : selected.accountStatus;

    if (newValue === currentValue) {
      setError("Choose a different value.");
      return;
    }

    // Second confirmation before changing real account access.
    const confirmed = window.confirm(
      `Confirm ${actionType} change?\n\n` +
      `Account: ${selected.displayName || selected.email}\n` +
      `Current: ${currentValue}\n` +
      `New: ${newValue}\n` +
      `Reason: ${cleanReason}\n\n` +
      "This will update the account in Firebase."
    );

    if (!confirmed) return;

    setSaving(true);
    setError("");
    setMessage("");

    try {
      const result =
        actionType === "role"
          ? await setAccountRole({
              targetUid: selected.uid,
              newRole: newValue,
              reason: cleanReason,
            })
          : await setAccountStatus({
              targetUid: selected.uid,
              newStatus: newValue,
              reason: cleanReason,
            });

      if (!result.data.saved) {
        throw new Error("The server did not confirm the change.");
      }

      dialog.current?.close();
      setSelected(null);
      setReason("");
      setNewValue("");
      setMessage("Account updated successfully.");

      await refreshAccounts();
    } catch (err) {
      const details =
        err instanceof Error
          ? err.message
          : "Unable to update account.";

      setError(details);
    } finally {
      setSaving(false);
    }
  }

  const currentValue = selected
    ? actionType === "role"
      ? selected.role
      : selected.accountStatus
    : "";

  const canSave =
    Boolean(newValue) &&
    newValue !== currentValue &&
    reason.trim().length >= 5 &&
    reason.trim().length <= 500 &&
    !saving;

  return (
    <main className="admin-page">
      <div className="admin-page-heading">
        <div>
          <h2>Account directory</h2>
          <p>View registered accounts and manage access to Amica.</p>
        </div>
      </div>

      <div className="admin-stack">
        {message && <p role="status" className="admin-success">{message}</p>}
        {error && !selected && (
          <div className="admin-stack">
            <p role="alert" className="admin-error">{error}</p>
            {!loading && !accounts.length && (
              <div><button type="button" onClick={() => {
                resetResults();
                setAttempt((value) => value + 1);
              }}>Try again</button></div>
            )}
          </div>
        )}

        <section className="admin-panel admin-stack" aria-labelledby="account-list">
          <h3 id="account-list">All accounts</h3>
          <div className="admin-account-filters">
            <label>Search loaded accounts
              <input type="search" placeholder="Name or email" value={search} onChange={(e) => setSearch(e.target.value)} />
            </label>
            <label>Role
              <select value={role} onChange={(e) => changeFilters(e.target.value, status)}>
                <option value="">All roles</option>
                <option value="user">User</option>
                <option value="support">Support</option>
                <option value="admin">Admin</option>
              </select>
            </label>
            <label>Status
              <select value={status} onChange={(e) => changeFilters(role, e.target.value)}>
                <option value="">All statuses</option>
                <option value="active">Active</option>
                <option value="inactive">Inactive</option>
                <option value="suspended">Suspended</option>
                <option value="disabled">Disabled</option>
              </select>
            </label>
            <button type="button" onClick={() => {
              setSearch("");
              changeFilters("", "");
            }}>Clear filters</button>
          </div>

          {loading ? <p role="status" className="admin-meta">Loading accounts…</p> : (
            <>
              {filteredAccounts.length > 0 ? (
                <>
                  <div className="admin-table-scroll admin-accounts-table-view" role="region" aria-label="Account results" tabIndex={0}>
                    <table className="admin-accounts-table">
                      <thead>
                        <tr>
                          {["Name", "Email", "Role", "Status", "Actions"].map((heading) => (
                            <th key={heading} scope="col">{heading}</th>
                          ))}
                        </tr>
                      </thead>
                      <tbody>
                        {filteredAccounts.map((account) => (
                          <tr key={account.uid}>
                            <th scope="row">{account.displayName || "Unnamed user"}</th>
                            <td>{account.email || "—"}</td>
                            <td>{account.role || "—"}</td>
                            <td><AccountStatus status={account.accountStatus} /></td>
                            <td><ManageAccountButton account={account} onManage={openManage} /></td>
                          </tr>
                        ))}
                      </tbody>
                    </table>
                  </div>
                  <ul className="admin-account-cards" role="list" aria-label="Account results">
                    {filteredAccounts.map((account) => (
                      <li className="admin-account-card" key={account.uid}>
                        <h4>{account.displayName || "Unnamed user"}</h4>
                        <dl>
                          <div className="admin-account-card-email">
                            <dt>Email</dt>
                            <dd>{account.email || "—"}</dd>
                          </div>
                          <div>
                            <dt>Role</dt>
                            <dd>{account.role || "—"}</dd>
                          </div>
                          <div>
                            <dt>Status</dt>
                            <dd><AccountStatus status={account.accountStatus} /></dd>
                          </div>
                        </dl>
                        <ManageAccountButton account={account} onManage={openManage} />
                      </li>
                    ))}
                  </ul>
                </>
              ) : !error && (
                <p role="status" className="admin-meta">
                  {accounts.length ? "No loaded accounts match your search." : "No accounts match these filters."}
                </p>
              )}
              {(!error || accounts.length > 0) && (
                <p className="admin-meta" role="status">
                  Showing {filteredAccounts.length} of {accounts.length} loaded accounts
                  {nextCursor ? " (more available)" : ""}
                </p>
              )}
              {nextCursor && (
                <div><button type="button" className="admin-primary" disabled={loadingMore} onClick={() => void loadMore()}>
                  {loadingMore ? "Loading…" : "Load more accounts"}
                </button></div>
              )}
            </>
          )}
        </section>
      </div>

      {selected && (
        <dialog
          ref={dialog}
          className="admin-account-dialog"
          aria-labelledby="manage-title"
          onCancel={(event) => {
            event.preventDefault();
            closeManage();
          }}
        >
          <div className="admin-stack">
            <h2 id="manage-title">Manage account</h2>
            <p className="admin-meta">
              {selected.displayName || "Unnamed user"}
              {selected.email && <><br />{selected.email}</>}
            </p>
            <label>Action
              <select value={actionType} disabled={saving} onChange={(event) => changeAction(event.target.value as ActionType)}>
                <option value="status">Change status</option>
                <option value="role">Change role</option>
              </select>
            </label>
            <p className="admin-meta">Current {actionType} <strong>{currentValue}</strong></p>
            <label>New {actionType}
              <select value={newValue} disabled={saving} onChange={(event) => setNewValue(event.target.value)}>
                <option value="">Select a new value</option>
                {actionType === "role" ? (
                  <>
                    <option value="user">User</option>
                    <option value="support">Support</option>
                    <option value="admin">Admin</option>
                  </>
                ) : (
                  <>
                    <option value="active">Active</option>
                    <option value="suspended">Suspended</option>
                    <option value="disabled">Disabled</option>
                  </>
                )}
              </select>
            </label>
            <label>Reason for change (required)
              <textarea
                value={reason}
                disabled={saving}
                onChange={(event) => setReason(event.target.value)}
                minLength={5}
                maxLength={500}
                rows={3}
                aria-describedby="account-reason-count"
                required
              />
            </label>
            <p id="account-reason-count" className="admin-meta">{reason.trim().length}/500 characters (minimum 5)</p>
            <p className="admin-error">Changes to account roles or statuses may affect access to Amica.</p>
            {error && <p role="alert" className="admin-error">{error}</p>}
            <div className="admin-dialog-actions">
              <button type="button" disabled={saving} onClick={closeManage}>Cancel</button>
              <button type="button" className="admin-primary" disabled={!canSave} onClick={() => void confirmChange()}>
                {saving ? "Saving…" : "Confirm change"}
              </button>
            </div>
          </div>
        </dialog>
      )}
    </main>
  );
}
