
import { useEffect, useMemo, useRef, useState } from "react";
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

const controlStyle = {
  padding: "12px 14px",
  border: "1px solid #EADDD7",
  borderRadius: 10,
  background: "#FFFFFF",
  color: "#173B36",
  fontSize: 14,
};

const cellStyle = {
  padding: 16,
  borderBottom: "1px solid #F0E7E2",
  fontSize: 14,
  color: "#173B36",
};

const primaryButton = {
  background: "#173B36",
  color: "#FFFFFF",
  border: "none",
  borderRadius: 10,
  padding: "12px 20px",
  cursor: "pointer",
};

export default function AccountsPage() {
  const [accounts, setAccounts] = useState<Account[]>([]);
  const [search, setSearch] = useState("");
  const [role, setRole] = useState("");
  const [status, setStatus] = useState("");
  const [nextCursor, setNextCursor] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadingMore, setLoadingMore] = useState(false);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");

  const [selected, setSelected] = useState<Account | null>(null);
  const [actionType, setActionType] = useState<ActionType>("status");
  const [newValue, setNewValue] = useState("");
  const [reason, setReason] = useState("");

  // Prevent old requests from overwriting newer results.
  const requestId = useRef(0);
  const busy = useRef(false);

  useEffect(() => {
    const id = ++requestId.current;
    setLoading(true);
    setAccounts([]);
    setNextCursor(null);
    setError("");

    async function load() {
      try {
        const result = await listAccounts({
          ...(role ? { role } : {}),
          ...(status ? { status } : {}),
        });

        if (id === requestId.current) {
          setAccounts(result.data.accounts);
          setNextCursor(result.data.nextCursor);
        }
      } catch (err) {
        console.error(err);
        if (id === requestId.current) {
          setError("Unable to load accounts.");
        }
      } finally {
        if (id === requestId.current) {
          setLoading(false);
        }
      }
    }

    void load();

    return () => {
      requestId.current++;
    };
  }, [role, status]);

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
    const id = requestId.current;
    setLoadingMore(true);
    setError("");

    try {
      const result = await listAccounts({
        ...(role ? { role } : {}),
        ...(status ? { status } : {}),
        cursor: nextCursor,
      });

      if (id === requestId.current) {
        setAccounts((previous) => [
          ...previous,
          ...result.data.accounts,
        ]);
        setNextCursor(result.data.nextCursor);
      }
    } catch (err) {
      console.error(err);
      if (id === requestId.current) {
        setError("Unable to load more accounts.");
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
    const id = ++requestId.current;
    setLoading(true);
    setAccounts([]);
    setNextCursor(null);

    try {
      const result = await listAccounts({
        ...(role ? { role } : {}),
        ...(status ? { status } : {}),
      });

      if (id === requestId.current) {
        setAccounts(result.data.accounts);
        setNextCursor(result.data.nextCursor);
      }
    } catch (err) {
      console.error(err);
      if (id === requestId.current) {
        setError("Change saved, but refreshing accounts failed.");
      }
    } finally {
      if (id === requestId.current) {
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

      setSelected(null);
      setReason("");
      setNewValue("");
      setMessage("Account updated successfully.");

      await refreshAccounts();
    } catch (err) {
      console.error("Account update failed:", err);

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
    <main style={{ padding: 32 }}>
      <div style={{ marginBottom: 28 }}>
        <h2 style={{ color: "#173B36", fontSize: 26 }}>
          Account Management
        </h2>
        <p style={{ color: "#75827E", fontSize: 14 }}>
          View and manage registered Amica accounts.
        </p>
      </div>

      {message && (
        <p role="status" style={{ color: "#28584D" }}>
          {message}
        </p>
      )}

      {error && (
        <p role="alert" style={{ color: "#B42318" }}>
          {error}
        </p>
      )}

      <section
        style={{
          background: "#FFFFFF",
          border: "1px solid #EADDD7",
          borderRadius: 16,
          padding: 24,
        }}
      >
        <h3 style={{ color: "#173B36", marginTop: 0 }}>
          All Accounts
        </h3>

        <div
          style={{
            display: "flex",
            flexWrap: "wrap",
            gap: 12,
            marginBottom: 24,
          }}
        >
          <input
            type="search"
            aria-label="Search accounts"
            placeholder="Search name or email..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            style={{ ...controlStyle, flex: "1 1 240px" }}
          />

          <select
            aria-label="Filter by role"
            value={role}
            onChange={(e) => setRole(e.target.value)}
            style={controlStyle}
          >
            <option value="">All Roles</option>
            <option value="user">User</option>
            <option value="support">Support</option>
            <option value="admin">Admin</option>
          </select>

          <select
            aria-label="Filter by status"
            value={status}
            onChange={(e) => setStatus(e.target.value)}
            style={controlStyle}
          >
            <option value="">All Statuses</option>
            <option value="active">Active</option>
            <option value="inactive">Inactive</option>
            <option value="suspended">Suspended</option>
            <option value="disabled">Disabled</option>
          </select>

          <button
            type="button"
            style={{ ...controlStyle, cursor: "pointer" }}
            onClick={() => {
              setSearch("");
              setRole("");
              setStatus("");
            }}
          >
            Clear Filters
          </button>
        </div>

        <div style={{ overflowX: "auto" }}>
          <table
            style={{
              width: "100%",
              borderCollapse: "collapse",
              textAlign: "left",
            }}
          >
            <thead>
              <tr style={{ background: "#F9EFEB" }}>
                {[
                  "Name",
                  "Email",
                  "Role",
                  "Status",
                  "Actions",
                ].map((heading) => (
                  <th key={heading} style={cellStyle}>
                    {heading}
                  </th>
                ))}
              </tr>
            </thead>

            <tbody>
              {loading ? (
                <tr>
                  <td colSpan={5} style={cellStyle}>
                    Loading accounts...
                  </td>
                </tr>
              ) : filteredAccounts.length === 0 ? (
                <tr>
                  <td
                    colSpan={5}
                    style={{ ...cellStyle, textAlign: "center" }}
                  >
                    No matching accounts found.
                  </td>
                </tr>
              ) : (
                filteredAccounts.map((account) => {
                  const isSelf =
                    account.uid === auth.currentUser?.uid;

                  return (
                    <tr key={account.uid}>
                      <td style={cellStyle}>
                        {account.displayName || "Unnamed User"}
                      </td>

                      <td style={cellStyle}>
                        {account.email || "—"}
                      </td>

                      <td style={cellStyle}>
                        {account.role || "—"}
                      </td>

                      <td style={cellStyle}>
                        <span
                          style={{
                            color:
                              account.accountStatus === "active"
                                ? "#28584D"
                                : "#C65B45",
                            fontWeight: 600,
                            textTransform: "capitalize",
                          }}
                        >
                          {account.accountStatus || "Unknown"}
                        </span>
                      </td>

                      <td style={cellStyle}>
                        <button
                          type="button"
                          disabled={isSelf}
                          title={
                            isSelf
                              ? "You cannot modify your own account"
                              : "Manage account"
                          }
                          onClick={() => openManage(account)}
                          style={{
                            ...primaryButton,
                            padding: "9px 14px",
                            opacity: isSelf ? 0.45 : 1,
                            cursor: isSelf
                              ? "not-allowed"
                              : "pointer",
                          }}
                        >
                          {isSelf ? "Your Account" : "Manage"}
                        </button>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>

        {nextCursor && !loading && (
          <div style={{ textAlign: "center", marginTop: 24 }}>
            <button
              type="button"
              style={primaryButton}
              disabled={loadingMore}
              onClick={() => void loadMore()}
            >
              {loadingMore ? "Loading..." : "Load More Accounts"}
            </button>
          </div>
        )}

        {!loading && (
          <p
            style={{
              color: "#75827E",
              fontSize: 12,
              marginTop: 20,
            }}
          >
            Showing {filteredAccounts.length} of{" "}
            {accounts.length} loaded accounts
            {nextCursor ? " (more available)" : ""}
          </p>
        )}
      </section>

      {selected && (
        <div
          role="presentation"
          style={{
            position: "fixed",
            inset: 0,
            background: "rgba(0,0,0,0.5)",
            display: "flex",
            justifyContent: "center",
            alignItems: "center",
            padding: 20,
            zIndex: 1000,
          }}
        >
          <section
            role="dialog"
            aria-modal="true"
            aria-labelledby="manage-title"
            style={{
              background: "#FFFFFF",
              borderRadius: 18,
              padding: 28,
              width: "100%",
              maxWidth: 480,
              maxHeight: "90vh",
              overflowY: "auto",
              display: "flex",
              flexDirection: "column",
              gap: 16,
            }}
          >
            <h2
              id="manage-title"
              style={{ margin: 0, color: "#173B36" }}
            >
              Manage Account
            </h2>

            <p style={{ margin: 0, color: "#75827E" }}>
              {selected.displayName || "Unnamed User"}
              <br />
              {selected.email}
            </p>

            <label htmlFor="action-type">Action</label>
            <select
              id="action-type"
              value={actionType}
              disabled={saving}
              onChange={(e) =>
                changeAction(e.target.value as ActionType)
              }
              style={controlStyle}
            >
              <option value="status">Change Status</option>
              <option value="role">Change Role</option>
            </select>

            <p style={{ margin: 0, fontSize: 13 }}>
              Current {actionType}:{" "}
              <strong>{currentValue}</strong>
            </p>

            <label htmlFor="new-value">
              New {actionType}
            </label>
            <select
              id="new-value"
              value={newValue}
              disabled={saving}
              onChange={(e) => setNewValue(e.target.value)}
              style={controlStyle}
            >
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

            <label htmlFor="change-reason">
              Reason for change (required)
            </label>
            <textarea
              id="change-reason"
              value={reason}
              disabled={saving}
              onChange={(e) => setReason(e.target.value)}
              placeholder="Explain why this change is needed..."
              minLength={5}
              maxLength={500}
              rows={4}
              style={{
                ...controlStyle,
                resize: "vertical",
                fontFamily: "inherit",
              }}
            />

            <p
              style={{
                margin: 0,
                fontSize: 12,
                color: "#75827E",
              }}
            >
              {reason.trim().length}/500 characters
              (minimum 5)
            </p>

            <p
              style={{
                background: "#FFF0EA",
                padding: 12,
                borderRadius: 10,
                fontSize: 13,
                color: "#9A4634",
              }}
            >
              Warning: Changes to account roles or statuses
              may affect user access to Amica.
            </p>

            <div
              style={{
                display: "flex",
                justifyContent: "flex-end",
                gap: 12,
              }}
            >
              <button
                type="button"
                onClick={closeManage}
                disabled={saving}
                style={{
                  ...controlStyle,
                  cursor: "pointer",
                }}
              >
                Cancel
              </button>

              <button
                type="button"
                onClick={() => void confirmChange()}
                disabled={!canSave}
                style={{
                  ...primaryButton,
                  opacity: canSave ? 1 : 0.5,
                  cursor: canSave ? "pointer" : "not-allowed",
                }}
              >
                {saving ? "Saving..." : "Confirm Change"}
              </button>
            </div>
          </section>
        </div>
      )}
    </main>
  );
}
