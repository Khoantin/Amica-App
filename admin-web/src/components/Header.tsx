import type { Ref } from "react";

export default function Header({ title, headingRef }: {
  title: string;
  headingRef: Ref<HTMLHeadingElement>;
}) {
  return (
    <header className="admin-header">
      <div>
        <p>Amica Administration Portal</p>
        <h1 ref={headingRef} tabIndex={-1}>{title}</h1>
      </div>
      <span className="admin-role">Administrator</span>
    </header>
  );
}
