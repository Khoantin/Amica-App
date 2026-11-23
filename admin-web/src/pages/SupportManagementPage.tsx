import { useEffect, useState, type FormEvent } from "react";
import { FirebaseError } from "firebase/app";
import { collection, getFirestore, limit, onSnapshot, orderBy, query, type Timestamp } from "firebase/firestore";
import { httpsCallable } from "firebase/functions";
import { app, functions } from "../lib/firebase";
import "./SupportManagementPage.css";

type SupportAccount = { uid: string; displayName: string };
type ConversationSummary = SupportAccount & {
  preview: string;
  lastMessageAt: Timestamp;
  lastSenderRole: "admin" | "support";
  unread: number;
};
type StaffMessage = {
  id: string;
  text: string;
  senderRole: "admin" | "support";
  createdAt: Timestamp | null;
};

const listAccounts = httpsCallable<
  { role: "support"; status: "active"; cursor: string | null },
  { accounts: SupportAccount[]; nextCursor: string | null }
>(functions, "listAdminAccounts");
const sendMessage = httpsCallable<
  { supportUid: string; text: string },
  { conversationId: string; messageId: string }
>(functions, "sendStaffMessage");
const markRead = httpsCallable<{ supportUid: string }, { conversationId: string }>(
  functions, "markStaffConversationRead"
);
const messageLimit = 50;
const adminLabel = "Amica Administrator";
const db = getFirestore(app);
const dateFormat = new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" });

function permissionDenied(error: unknown) {
  return error instanceof FirebaseError &&
    ["permission-denied", "functions/permission-denied", "unauthenticated", "functions/unauthenticated"].includes(error.code);
}

function errorMessage(error: unknown, fallback: string) {
  if (permissionDenied(error)) return "Access denied. Sign in with an active administrator account.";
  if (error instanceof FirebaseError && [
    "functions/failed-precondition", "functions/invalid-argument", "functions/resource-exhausted",
  ].includes(error.code)) {
    return error.message || fallback;
  }
  return fallback;
}

function accountLabel(account: SupportAccount) {
  return account.displayName.trim() || "Unnamed support account";
}

export default function SupportManagementPage() {
  const [conversations, setConversations] = useState<ConversationSummary[]>([]);
  const [selectedAccount, setSelectedAccount] = useState<SupportAccount | null>(null);
  const [showDirectory, setShowDirectory] = useState(false);
  const [loading, setLoading] = useState(true);
  const [problem, setProblem] = useState<string | null>(null);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    const inbox = query(collection(db, "staffConversations"), orderBy("lastMessageAt", "desc"));
    return onSnapshot(inbox, { includeMetadataChanges: true }, (snapshot) => {
      // Show staff data only after the server authorizes the current session.
      if (snapshot.metadata.fromCache) return;
      setConversations(snapshot.docs.map((document) => ({
        uid: document.id,
        displayName: document.get("supportDisplayName") as string,
        preview: document.get("lastMessagePreview") as string,
        lastMessageAt: document.get("lastMessageAt") as Timestamp,
        lastSenderRole: document.get("lastSenderRole") as ConversationSummary["lastSenderRole"],
        unread: document.get("adminUnread") as number,
      })));
      setLoading(false);
    }, (error) => {
      setConversations([]);
      setSelectedAccount(null);
      setShowDirectory(false);
      setProblem(errorMessage(error, "Unable to load staff conversations. Try again."));
      setLoading(false);
    });
  }, [attempt]);

  const selected = conversations.find(({ uid }) => uid === selectedAccount?.uid) ?? selectedAccount;

  function selectAccount(account: SupportAccount) {
    setSelectedAccount(account);
    setShowDirectory(false);
  }

  return (
    <main className="admin-page support-management">
      <div className="admin-page-heading"><h2>Staff messaging</h2></div>
      <div className="sm-workspace">
        <section className="sm-panel sm-stack" aria-labelledby="support-inbox">
          <div className="sm-actions sm-thread-heading">
            <h3 id="support-inbox">Conversations</h3>
            <button type="button" aria-expanded={showDirectory} disabled={loading || problem !== null}
              onClick={() => setShowDirectory((open) => !open)}>
              {showDirectory ? "Close directory" : "New message"}
            </button>
          </div>
          {loading ? <p role="status">Loading conversations…</p> : problem ? (
            <>
              <p className="sm-error" role="alert">{problem}</p>
              <div><button type="button" onClick={() => {
                setLoading(true);
                setProblem(null);
                setAttempt((value) => value + 1);
              }}>Try again</button></div>
            </>
          ) : conversations.length === 0 ? <p>No staff conversations yet.</p> : (
            <ul className="sm-directory">
              {conversations.map((conversation) => {
                const lastMessageAt = conversation.lastMessageAt.toDate();
                return (
                  <li key={conversation.uid}>
                    <button type="button" aria-pressed={selected?.uid === conversation.uid}
                      onClick={() => selectAccount(conversation)}>
                      <span className="sm-inbox-row">
                        <strong>{accountLabel(conversation)}</strong>
                        {conversation.unread > 0 && (
                          <span className="sm-unread">{conversation.unread} unread</span>
                        )}
                      </span>
                      <span className="sm-preview">
                        {conversation.lastSenderRole === "admin" && adminLabel + ": "}
                        {conversation.preview}
                      </span>
                      <time dateTime={lastMessageAt.toISOString()}>{dateFormat.format(lastMessageAt)}</time>
                    </button>
                  </li>
                );
              })}
            </ul>
          )}
          {showDirectory && <SupportDirectory onSelect={selectAccount} />}
        </section>
        {selected ? <StaffConversation key={selected.uid} account={selected} /> : (
          <section className="sm-panel sm-placeholder" aria-label="Conversation">
            <p>{problem ? "Staff conversations are unavailable." : "Select a conversation or start a new message."}</p>
          </section>
        )}
      </div>
      <section className="sm-panel sm-pairing" aria-labelledby="support-pairing">
        <h3 id="support-pairing">Support pairing</h3>
        <p>Users and support accounts manage their own pairing requests. The admin portal has no access to pairing codes or connection records.</p>
      </section>
    </main>
  );
}

function SupportDirectory({ onSelect }: { onSelect: (account: SupportAccount) => void }) {
  const [accounts, setAccounts] = useState<SupportAccount[]>([]);
  const [search, setSearch] = useState("");
  const [cursors, setCursors] = useState<Array<string | null>>([null]);
  const [nextCursor, setNextCursor] = useState<string | null>(null);
  const [attempt, setAttempt] = useState(0);
  const [loading, setLoading] = useState(true);
  const [problem, setProblem] = useState<{ text: string; denied: boolean } | null>(null);
  const cursor = cursors.at(-1) ?? null;
  const nameQuery = search.trim().toLowerCase();
  const visibleAccounts = accounts.filter((account) => accountLabel(account).toLowerCase().includes(nameQuery));

  useEffect(() => {
    let current = true;
    listAccounts({ role: "support", status: "active", cursor }).then(
      ({ data }) => {
        if (!current) return;
        setAccounts(data.accounts.map(({ uid, displayName }) => ({ uid, displayName })));
        setNextCursor(data.nextCursor);
        setLoading(false);
      },
      (error: unknown) => {
        if (!current) return;
        setProblem({
          text: errorMessage(error, "Unable to load support accounts. Try again."),
          denied: permissionDenied(error),
        });
        setLoading(false);
      }
    );
    return () => { current = false; };
  }, [attempt, cursor]);

  function loadPage(next: Array<string | null>) {
    setProblem(null);
    setLoading(true);
    setCursors(next);
    setAttempt((value) => value + 1);
  }

  return (
    <section className="sm-directory-picker sm-stack" aria-labelledby="support-directory">
      <h4 id="support-directory">Active support accounts</h4>
      {loading ? <p role="status">Loading support accounts…</p> : problem ? (
        <>
          <p className="sm-error" role="alert">{problem.text}</p>
          {!problem.denied && (
            <div><button type="button" onClick={() => loadPage(cursors)}>Try again</button></div>
          )}
        </>
      ) : (
        <>
          <label className="sm-search">
            Search loaded accounts
            <input
              type="search"
              value={search}
              onChange={(event) => setSearch(event.target.value)}
              placeholder="Search by display name"
              aria-controls={visibleAccounts.length ? "support-account-results" : undefined}
            />
          </label>
          {accounts.length === 0 ? <p role="status">No active support accounts on this page.</p> : visibleAccounts.length === 0 ? (
            <p role="status">No matches on this page. Clear the search or check another page.</p>
          ) : (
            <ul className="sm-directory" id="support-account-results">
              {visibleAccounts.map((account) => (
                <li key={account.uid}>
                  <button
                    type="button"
                    onClick={() => onSelect(account)}
                  >
                    {accountLabel(account)}
                    {accounts.filter((item) => accountLabel(item) === accountLabel(account)).length > 1 &&
                      <small>Account ending in {account.uid.slice(-6)}</small>}
                  </button>
                </li>
              ))}
            </ul>
          )}
          {(cursors.length > 1 || nextCursor) && (
            <div className="sm-actions" aria-label="Support account pages">
              <button type="button" disabled={cursors.length === 1} onClick={() => loadPage(cursors.slice(0, -1))}>Previous</button>
              <button type="button" disabled={!nextCursor} onClick={() => loadPage([...cursors, nextCursor])}>Next</button>
            </div>
          )}
        </>
      )}
    </section>
  );
}

function StaffConversation({ account }: { account: SupportAccount }) {
  const [messages, setMessages] = useState<StaffMessage[]>([]);
  const [loading, setLoading] = useState(true);
  const [readProblem, setReadProblem] = useState<{ text: string; denied: boolean } | null>(null);
  const [attempt, setAttempt] = useState(0);
  const [text, setText] = useState("");
  const [pending, setPending] = useState<"send" | "read" | null>(null);
  const [feedback, setFeedback] = useState<{ text: string; error: boolean } | null>(null);

  useEffect(() => {
    const recent = query(
      collection(db, "staffConversations", account.uid, "messages"),
      orderBy("createdAt", "desc"),
      limit(messageLimit)
    );
    return onSnapshot(recent, { includeMetadataChanges: true }, (snapshot) => {
      if (snapshot.metadata.fromCache) return;
      setMessages(snapshot.docs.map((document) => ({
        id: document.id,
        text: document.get("text") as StaffMessage["text"],
        senderRole: document.get("senderRole") as StaffMessage["senderRole"],
        createdAt: document.get("createdAt") as StaffMessage["createdAt"],
      })).reverse());
      setLoading(false);
    }, (error) => {
      setMessages([]);
      setReadProblem({
        text: errorMessage(error, "Unable to load this conversation. Try again."),
        denied: permissionDenied(error),
      });
      setLoading(false);
    });
  }, [account.uid, attempt]);

  function reloadMessages() {
    setLoading(true);
    setReadProblem(null);
    setAttempt((value) => value + 1);
  }

  async function run(action: "send" | "read") {
    if (pending || loading || readProblem) return;
    const trimmed = text.trim();
    if (action === "send" && (!trimmed || trimmed.length > 2000)) {
      setFeedback({ text: "Enter a message between 1 and 2,000 characters.", error: true });
      return;
    }
    setPending(action);
    setFeedback(null);
    try {
      if (action === "send") {
        await sendMessage({ supportUid: account.uid, text: trimmed });
        setText("");
      } else {
        await markRead({ supportUid: account.uid });
      }
      setFeedback({ text: action === "send" ? "Message sent." : "Conversation marked as read.", error: false });
    } catch (error) {
      setFeedback({
        text: errorMessage(error, action === "send"
          ? "Firebase did not confirm the send. Check the conversation before retrying."
          : "Unable to mark this conversation as read. Try again."),
        error: true,
      });
    } finally {
      setPending(null);
    }
  }

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    void run("send");
  }

  return (
    <section className="sm-panel sm-stack" aria-labelledby="support-thread">
      <div className="sm-actions sm-thread-heading">
        <h3 id="support-thread">{accountLabel(account)}</h3>
      </div>
      {loading ? <p role="status">Loading conversation…</p> : readProblem ? (
        <>
          <p className="sm-error" role="alert">{readProblem.text}</p>
          {!readProblem.denied && (
            <div><button type="button" onClick={reloadMessages}>Try again</button></div>
          )}
        </>
      ) : (
        <>
          {messages.length === 0 ? <p role="status">No staff messages yet.</p> : (
            <>
              {messages.length === messageLimit && <p>Showing the latest {messageLimit} messages.</p>}
              <ol className="sm-messages" aria-label="Staff messages">
                {messages.map((message) => (
                  <li className={message.senderRole === "admin" ? "sm-from-admin" : undefined} key={message.id}>
                    <div>
                      <strong>{message.senderRole === "admin" ? adminLabel : accountLabel(account)}</strong>
                      {message.createdAt && (
                        <time dateTime={message.createdAt.toDate().toISOString()}>
                          {dateFormat.format(message.createdAt.toDate())}
                        </time>
                      )}
                    </div>
                    <p>{message.text}</p>
                  </li>
                ))}
              </ol>
            </>
          )}
          <form className="sm-stack sm-composer" onSubmit={submit}>
            <label htmlFor="staff-message">Staff message</label>
            <p className="sm-reminder" id="staff-message-reminder">
              Support staff see your messages as 'Amica Administrator'. Don't include your name.
            </p>
            <textarea id="staff-message" aria-describedby="staff-message-reminder"
              value={text} maxLength={2000} rows={3} required disabled={pending !== null}
              onChange={(event) => setText(event.target.value)} />
            <div className="sm-actions">
              <button type="submit" className="admin-primary" disabled={pending !== null}>
                {pending === "send" ? "Sending…" : "Send message"}
              </button>
              {messages.length > 0 && (
                <button type="button" disabled={pending !== null} onClick={() => void run("read")}>
                  {pending === "read" ? "Marking as read…" : "Mark as read"}
                </button>
              )}
            </div>
            {feedback && <p className={feedback.error ? "sm-error" : undefined} role={feedback.error ? "alert" : "status"}>{feedback.text}</p>}
          </form>
        </>
      )}
    </section>
  );
}
