// The code editor (CodeMirror 6): line numbers, Java colours, auto-indent and bracket matching.
import { useEffect, useRef } from 'react';
import { EditorView, basicSetup } from 'codemirror';
import { keymap } from '@codemirror/view';
import { indentWithTab } from '@codemirror/commands';
import { java } from '@codemirror/lang-java';
import { oneDark } from '@codemirror/theme-one-dark';

// One font for the whole editor (set on .cm-scroller, as CodeMirror recommends), so the line
// numbers and the code always have the same line height.
const look = EditorView.theme({
  '&': { fontSize: '14px', backgroundColor: '#0f1a17' },
  '.cm-scroller': {
    minHeight: '340px',
    fontFamily: 'ui-monospace, "Cascadia Code", Consolas, Menlo, "Liberation Mono", monospace',
    fontVariantLigatures: 'none',
    lineHeight: '1.6',
  },
  '.cm-gutters': { backgroundColor: '#0f1a17', borderRight: '1px solid #22322d' },
});

export default function CodeEditor({ value, onChange, onRun, label }) {
  const host = useRef(null);
  const view = useRef(null);
  const onChangeRef = useRef(onChange);
  const onRunRef = useRef(onRun);
  onChangeRef.current = onChange;
  onRunRef.current = onRun;

  useEffect(() => {
    view.current = new EditorView({
      doc: value,
      parent: host.current,
      extensions: [
        basicSetup,
        java(),
        oneDark,
        look,
        keymap.of([{ key: 'Mod-Enter', run: () => { onRunRef.current?.(); return true; } }, indentWithTab]),
        EditorView.contentAttributes.of({ 'aria-label': label ?? 'Java code' }),
        EditorView.updateListener.of((update) => {
          if (update.docChanged) onChangeRef.current?.(update.state.doc.toString());
        }),
      ],
    });
    return () => view.current.destroy();
    // The editor is created once; later value changes are applied by the effect below.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    const editor = view.current;
    if (editor && editor.state.doc.toString() !== value) {
      editor.dispatch({ changes: { from: 0, to: editor.state.doc.length, insert: value } });
    }
  }, [value]);

  return <div className="editor" ref={host} />;
}
