export function renderInlineBold(text: string) {
  const parts = text.split(/(\*\*[^*]+\*\*)/g);
  return parts.map((part, i) =>
    part.startsWith("**") && part.endsWith("**") ? (
      <strong key={i}>{part.slice(2, -2)}</strong>
    ) : (
      <span key={i}>{part}</span>
    )
  );
}

export function renderAnswer(text: string) {
  const lines = text.split("\n").filter((line) => line.trim() !== "");
  return lines.map((line, i) => (
    <p key={i} className={i > 0 ? "mt-2" : ""}>
      {renderInlineBold(line)}
    </p>
  ));
}

export function boldMarkdownToHtml(text: string): string {
  return text.replace(/\*\*([^*]+)\*\*/g, "<strong>$1</strong>");
}