import { useEffect, useId, useState } from 'react';

/** A diagram drawn by Mermaid (loaded on demand). If it cannot be drawn, the source is shown as text so nothing is lost. */
export default function MermaidView({ source, caption }: { source: string; caption?: string }) {
  const rawId = useId().replace(/[^a-zA-Z0-9]/g, '');
  const [svg, setSvg] = useState<string | null>(null);
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    let live = true;
    import('mermaid')
      .then(async (m) => {
        m.default.initialize({ startOnLoad: false, securityLevel: 'strict', theme: 'neutral' });
        const out = await m.default.render(`mmd${rawId}`, source);
        if (live) setSvg(out.svg);
      })
      .catch(() => live && setFailed(true));
    return () => {
      live = false;
    };
  }, [source, rawId]);
  return (
    <figure className="visual">
      {svg && !failed ? (
        <div role="img" aria-label={caption || 'Diagram'} dangerouslySetInnerHTML={{ __html: svg }} />
      ) : (
        <pre tabIndex={0} aria-label={failed ? 'Diagram source (the diagram could not be drawn)' : 'Diagram loading'}><code>{source}</code></pre>
      )}
      {caption && <figcaption>{caption}</figcaption>}
    </figure>
  );
}
