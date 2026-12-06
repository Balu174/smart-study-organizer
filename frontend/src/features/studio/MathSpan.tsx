import { useEffect, useState } from 'react';

/** A formula rendered with KaTeX (loaded on demand). If KaTeX fails, the plain formula text is shown instead. */
export default function MathSpan({ tex, display = false }: { tex: string; display?: boolean }) {
  const [html, setHtml] = useState<string | null>(null);
  useEffect(() => {
    let live = true;
    import('katex')
      .then(async (k) => {
        await import('katex/dist/katex.min.css');
        const out = k.default.renderToString(tex, { throwOnError: false, displayMode: display, trust: false, output: 'htmlAndMathml' });
        if (live) setHtml(out);
      })
      .catch(() => live && setHtml(null));
    return () => {
      live = false;
    };
  }, [tex, display]);
  if (html === null) return <code className="math-fallback">{tex}</code>;
  // KaTeX output is generated from the formula by the library (trust:false); it is not raw user HTML.
  return <span className="math" dangerouslySetInnerHTML={{ __html: html }} />;
}
