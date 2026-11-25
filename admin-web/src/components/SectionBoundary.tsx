import { Component, type ReactNode } from "react";

export default class SectionBoundary extends Component<{ children: ReactNode }, { failed: boolean }> {
  state = { failed: false };

  static getDerivedStateFromError() {
    return { failed: true };
  }

  render() {
    return this.state.failed ? (
      <main className="admin-page">
        <div className="admin-panel">
          <h2>This section could not open</h2>
          <p role="alert">Reload the portal to try again.</p>
          <button type="button" className="admin-button" onClick={() => window.location.reload()}>Reload portal</button>
        </div>
      </main>
    ) : this.props.children;
  }
}
