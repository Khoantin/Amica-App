import { useCallback, useEffect, useRef, useState } from "react";

const menuItems = [
  { id: "dashboard", label: "Dashboard", icon: "▦" },
  { id: "accounts", label: "Accounts", icon: "◎" },
  { id: "emergencies", label: "Emergencies", icon: "△" },
  { id: "resources", label: "Regional Resources", icon: "▤" },
  { id: "guides", label: "Emergency Guides", icon: "☷" },
  { id: "support", label: "Support", icon: "◇" },
] as const;

export type AdminSection = (typeof menuItems)[number]["id"];

type SidebarProps = {
  activePage: AdminSection;
  onNavigate: (page: AdminSection, source?: "drawer") => void;
  onLogout: () => void;
};

export default function Sidebar({ activePage, onNavigate, onLogout }: SidebarProps) {
  const [open, setOpen] = useState(false);
  const toggle = useRef<HTMLButtonElement>(null);
  const drawer = useRef<HTMLDialogElement>(null);
  const closeButton = useRef<HTMLButtonElement>(null);
  const logoutButton = useRef<HTMLButtonElement>(null);
  const backdropPressed = useRef(false);

  const closeDrawer = useCallback(() => {
    if (!drawer.current?.open) return;
    drawer.current.close();
    setOpen(false);
    toggle.current?.focus({ preventScroll: true });
  }, []);

  useEffect(() => {
    const mobile = window.matchMedia("(max-width: 768px)");
    function closeOnDesktop(event: MediaQueryListEvent) {
      if (!event.matches) closeDrawer();
    }
    mobile.addEventListener("change", closeOnDesktop);
    return () => mobile.removeEventListener("change", closeOnDesktop);
  }, [closeDrawer]);

  function openDrawer() {
    if (!drawer.current || drawer.current.open) return;
    backdropPressed.current = false;
    drawer.current.showModal();
    setOpen(true);
    closeButton.current?.focus({ preventScroll: true });
  }

  return (
    <>
      <aside className="admin-sidebar">
        <div className="admin-sidebar-top"><Brand /></div>
        <div className="admin-sidebar-content">
          <Navigation activePage={activePage} onNavigate={onNavigate} />
          <button className="admin-logout" type="button" onClick={onLogout}>Log out</button>
        </div>
      </aside>

      <div className="admin-mobile-header">
        <button
          ref={toggle}
          className="admin-menu-toggle"
          type="button"
          aria-label={open ? "Close navigation menu" : "Open navigation menu"}
          aria-expanded={open}
          aria-haspopup="dialog"
          aria-controls="admin-mobile-drawer"
          onClick={openDrawer}
        >
          <span className="admin-menu-icon" aria-hidden="true" />
        </button>
        <Brand />
      </div>

      <dialog
        id="admin-mobile-drawer"
        className="admin-mobile-drawer"
        ref={drawer}
        aria-label="Amica navigation"
        onCancel={(event) => {
          event.preventDefault();
          closeDrawer();
        }}
        onPointerDown={(event) => {
          backdropPressed.current = event.target === event.currentTarget;
        }}
        onClick={(event) => {
          if (backdropPressed.current && event.target === event.currentTarget) closeDrawer();
          backdropPressed.current = false;
        }}
        onKeyDown={(event) => {
          if (event.key !== "Tab") return;
          if (event.shiftKey && event.target === closeButton.current) {
            event.preventDefault();
            logoutButton.current?.focus();
          } else if (!event.shiftKey && event.target === logoutButton.current) {
            event.preventDefault();
            closeButton.current?.focus();
          }
        }}
      >
        <div className="admin-drawer-panel">
          <div className="admin-sidebar-top">
            <Brand />
            <button ref={closeButton} className="admin-drawer-close" type="button" onClick={closeDrawer}>
              <span aria-hidden="true">×</span> Close
            </button>
          </div>
          <div className="admin-sidebar-content">
            <Navigation activePage={activePage} onNavigate={(page) => {
              closeDrawer();
              onNavigate(page, "drawer");
            }} />
            <button ref={logoutButton} className="admin-logout" type="button" onClick={() => {
              closeDrawer();
              onLogout();
            }}>Log out</button>
          </div>
        </div>
      </dialog>
    </>
  );
}

function Brand() {
  return (
    <div className="admin-brand">
      <strong>Amica</strong>
      <span>YOUR SAFE FRIEND</span>
    </div>
  );
}

function Navigation({ activePage, onNavigate }: Pick<SidebarProps, "activePage" | "onNavigate">) {
  return (
    <nav aria-label="Admin navigation">
      <ul>
        {menuItems.map(({ id, label, icon }) => (
          <li key={id}>
            <button type="button" aria-current={activePage === id ? "page" : undefined} onClick={() => onNavigate(id)}>
              <span aria-hidden="true">{icon}</span>
              {label}
            </button>
          </li>
        ))}
      </ul>
    </nav>
  );
}
