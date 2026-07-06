'use client';

import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useParams } from 'next/navigation';
import Link from 'next/link';
import dynamic from 'next/dynamic';
import { Client } from '@stomp/stompjs';
import { StreamLanguage } from '@codemirror/language';
import { stex } from '@codemirror/legacy-modes/mode/stex';
import { material } from '@uiw/codemirror-theme-material';
import { api, apiBlob, downloadUrl, getToken, WS_URL } from '@/lib/api';
import FileTree from '@/components/FileTree';
import GitDrawer from '@/components/GitDrawer';
import ChatDrawer from '@/components/ChatDrawer';
import ShareModal from '@/components/ShareModal';
import PromptModal from '@/components/PromptModal';
import ConfirmModal from '@/components/ConfirmModal';

const CodeMirror = dynamic(() => import('@uiw/react-codemirror'), { ssr: false });

const TEXTUAL = /\.(tex|bib|txt|md|cls|sty|csv|json|yml|yaml|log|gitignore)$/i;

export default function EditorPage() {
  const { id: projectId } = useParams();

  const [me, setMe] = useState(null);
  const [project, setProject] = useState(null);
  const [tree, setTree] = useState([]);
  const [currentPath, setCurrentPath] = useState(null);
  const [content, setContent] = useState('');
  const [saveState, setSaveState] = useState('');
  const [compiling, setCompiling] = useState(false);
  const [compileState, setCompileState] = useState('');
  const [pdfUrl, setPdfUrl] = useState(null);
  const [log, setLog] = useState('');
  const [errCount, setErrCount] = useState(0);
  const [outputTab, setOutputTab] = useState('pdf');
  const [compileFailed, setCompileFailed] = useState(false);
  const [firstError, setFirstError] = useState(null);
  const [drawer, setDrawer] = useState(null); // 'git' | 'chat' | null
  const [shareOpen, setShareOpen] = useState(false);
  const [chatMessages, setChatMessages] = useState([]);
  const [online, setOnline] = useState([]); // usernames currently connected (excluding me)
  const [dialog, setDialog] = useState(null); // { type: 'prompt'|'confirm', ...props }
  const [toast, setToast] = useState('');

  // resizable panes (px widths for the left file pane and right PDF pane)
  const [leftWidth, setLeftWidth] = useState(220);
  const [rightWidth, setRightWidth] = useState(480);
  const [dragging, setDragging] = useState(false);

  const clientId = useMemo(() => Math.random().toString(36).slice(2), []);
  const stompRef = useRef(null);
  const dirtyRef = useRef(false);
  const saveTimerRef = useRef(null);
  const remoteUpdateRef = useRef(false);
  const currentPathRef = useRef(null);
  const contentRef = useRef('');
  const meRef = useRef(null);
  const leftWidthRef = useRef(220);
  const rightWidthRef = useRef(480);

  currentPathRef.current = currentPath;
  contentRef.current = content;
  meRef.current = me;
  leftWidthRef.current = leftWidth;
  rightWidthRef.current = rightWidth;

  const myRole = project?.myRole || 'VIEWER';
  const readOnly = myRole === 'VIEWER';

  const extensions = useMemo(() => [StreamLanguage.define(stex)], []);

  /* ---------- data loading ---------- */

  const loadTree = useCallback(async () => {
    setTree(await api(`/api/projects/${projectId}/files`));
  }, [projectId]);

  const refreshPdf = useCallback(async () => {
    try {
      const blob = await apiBlob(`/api/projects/${projectId}/pdf`);
      setPdfUrl((old) => {
        if (old) URL.revokeObjectURL(old);
        return URL.createObjectURL(blob);
      });
    } catch {
      /* no pdf yet */
    }
  }, [projectId]);

  const openFile = useCallback(async (path) => {
    if (!TEXTUAL.test(path) && path.includes('.')) {
      window.open(downloadUrl(`/api/projects/${projectId}/files/raw?path=${encodeURIComponent(path)}`), '_blank');
      return;
    }
    const data = await api(`/api/projects/${projectId}/files/content?path=${encodeURIComponent(path)}`);
    remoteUpdateRef.current = true;
    setCurrentPath(path);
    setContent(data.content);
    dirtyRef.current = false;
    setSaveState('');
  }, [projectId]);

  /* ---------- saving ---------- */

  const saveNow = useCallback(async () => {
    clearTimeout(saveTimerRef.current);
    const path = currentPathRef.current;
    if (!path || !dirtyRef.current) return;
    dirtyRef.current = false;
    const body = { path, content: contentRef.current };
    try {
      const stomp = stompRef.current;
      if (stomp?.connected) {
        stomp.publish({
          destination: `/app/project/${projectId}/edit`,
          body: JSON.stringify({ ...body, clientId })
        });
      } else {
        await api(`/api/projects/${projectId}/files/content`, { method: 'PUT', body });
      }
      setSaveState('saved ✓');
    } catch (e) {
      dirtyRef.current = true;
      setSaveState('save failed: ' + e.message);
    }
  }, [projectId, clientId]);

  const onEdit = useCallback((value) => {
    if (remoteUpdateRef.current) {
      remoteUpdateRef.current = false;
      return;
    }
    setContent(value);
    if (readOnly) return;
    dirtyRef.current = true;
    setSaveState('unsaved changes…');
    clearTimeout(saveTimerRef.current);
    saveTimerRef.current = setTimeout(saveNow, 1200);
  }, [saveNow, readOnly]);

  /* ---------- compiling ---------- */

  const compileNow = useCallback(async () => {
    await saveNow();
    setCompiling(true);
    setCompileState('');
    try {
      const result = await api(`/api/projects/${projectId}/compile`, { method: 'POST' });
      setLog(result.log || '(no output)');
      setErrCount(result.errors?.length || 0);
      setFirstError(result.errors?.[0] || null);
      if (result.compiled) {
        setCompileFailed(false);
        setCompileState('✓ ' + new Date().toLocaleTimeString());
        await refreshPdf();
        setOutputTab('pdf');
      } else {
        setCompileFailed(true);
        setCompileState('✗ failed');
        setOutputTab('log');
      }
    } catch (e) {
      setCompileFailed(true);
      setCompileState('✗ ' + e.message);
    } finally {
      setCompiling(false);
    }
  }, [projectId, saveNow, refreshPdf]);

  /* ---------- websocket collab ---------- */

  useEffect(() => {
    if (!me) return;

    const stomp = new Client({
      brokerURL: WS_URL,
      connectHeaders: { Authorization: `Bearer ${getToken()}` },
      reconnectDelay: 3000
    });

    stomp.onConnect = () => {
      stomp.subscribe(`/topic/project/${projectId}`, (frame) => {
        const msg = JSON.parse(frame.body);
        switch (msg.type) {
          case 'edit':
            if (msg.clientId !== clientId && msg.path === currentPathRef.current) {
              remoteUpdateRef.current = true;
              setContent(msg.content);
              dirtyRef.current = false;
              setSaveState(`updated by ${msg.user}`);
            }
            break;
          case 'presence':
            // server sends the authoritative roster; show everyone but ourselves
            setOnline((msg.users || []).filter((u) => u !== meRef.current?.username));
            break;
          case 'chat':
            // append unless we already have it (history + own echo can overlap)
            setChatMessages((prev) =>
              prev.some((m) => m.id && m.id === msg.id) ? prev : [...prev, msg]);
            break;
          case 'cursor':
          default:
            break;
        }
      });
      stomp.publish({
        destination: `/app/project/${projectId}/presence`,
        body: JSON.stringify({ status: 'join' })
      });
    };

    stomp.activate();
    stompRef.current = stomp;

    return () => {
      if (stomp.connected) {
        stomp.publish({
          destination: `/app/project/${projectId}/presence`,
          body: JSON.stringify({ status: 'leave' })
        });
      }
      stomp.deactivate();
      stompRef.current = null;
    };
  }, [me, projectId, clientId]);

  const sendChat = useCallback((text) => {
    stompRef.current?.publish({
      destination: `/app/project/${projectId}/chat`,
      body: JSON.stringify({ text })
    });
  }, [projectId]);

  useEffect(() => {
    if (!toast) return;
    const t = setTimeout(() => setToast(''), 3000);
    return () => clearTimeout(t);
  }, [toast]);

  /* ---------- resizable panes ---------- */

  useEffect(() => {
    try {
      const saved = JSON.parse(localStorage.getItem('texleaf_panes') || '{}');
      if (saved.left) setLeftWidth(saved.left);
      if (saved.right) setRightWidth(saved.right);
    } catch { /* ignore */ }
  }, []);

  const clamp = (v, lo, hi) => Math.max(lo, Math.min(hi, v));

  const startDrag = useCallback((e, which) => {
    e.preventDefault();
    const startX = e.clientX;
    const startLeft = leftWidthRef.current;
    const startRight = rightWidthRef.current;
    setDragging(true);
    const onMove = (ev) => {
      const dx = ev.clientX - startX;
      if (which === 'left') {
        setLeftWidth(clamp(startLeft + dx, 150, Math.min(500, window.innerWidth - 500)));
      } else {
        setRightWidth(clamp(startRight - dx, 240, window.innerWidth - 420));
      }
    };
    const onUp = () => {
      window.removeEventListener('pointermove', onMove);
      window.removeEventListener('pointerup', onUp);
      setDragging(false);
      localStorage.setItem('texleaf_panes',
        JSON.stringify({ left: leftWidthRef.current, right: rightWidthRef.current }));
    };
    window.addEventListener('pointermove', onMove);
    window.addEventListener('pointerup', onUp);
  }, []);

  /* ---------- file ops ---------- */

  function newFileIn(folder) {
    const prefix = folder ? folder.replace(/\/?$/, '/') : '';
    setDialog({
      type: 'prompt',
      title: 'New file',
      label: 'File path',
      initialValue: prefix,
      placeholder: 'chapters/intro.tex',
      hint: 'Use / to place the file inside a folder — folders are created as needed.',
      confirmLabel: 'Create file',
      onSubmit: async (path) => {
        await api(`/api/projects/${projectId}/files`, { method: 'POST', body: { path, type: 'file' } });
        await loadTree();
        await openFile(path);
      },
    });
  }

  function newFile() { newFileIn(''); }

  function newFolder() {
    setDialog({
      type: 'prompt',
      title: 'New folder',
      label: 'Folder path',
      placeholder: 'figures',
      confirmLabel: 'Create folder',
      onSubmit: async (path) => {
        await api(`/api/projects/${projectId}/files`, { method: 'POST', body: { path, type: 'folder' } });
        await loadTree();
      },
    });
  }

  async function uploadFiles(files) {
    try {
      for (const file of files) {
        const form = new FormData();
        form.append('file', file);
        await api(`/api/projects/${projectId}/files/upload`, { method: 'POST', body: form });
      }
      loadTree();
    } catch (e) { setToast(e.message); }
  }

  function renamePath(from) {
    if (!from) return;
    setDialog({
      type: 'prompt',
      title: 'Rename / move',
      label: 'New path',
      initialValue: from,
      confirmLabel: 'Rename',
      onSubmit: async (to) => {
        if (to === from) return;
        await api(`/api/projects/${projectId}/files/rename`, { method: 'POST', body: { from, to } });
        if (currentPathRef.current === from) setCurrentPath(to);
        await loadTree();
      },
    });
  }

  function deletePath(path, isFolder) {
    if (!path) return;
    setDialog({
      type: 'confirm',
      title: `Delete ${isFolder ? 'folder' : 'file'}`,
      message: isFolder
        ? `Delete the folder "${path}" and everything inside it? If it was committed you can still restore it from Git history.`
        : `Delete "${path}"? If it was committed you can still restore it from Git history.`,
      confirmLabel: 'Delete',
      danger: true,
      onConfirm: async () => {
        await api(`/api/projects/${projectId}/files?path=${encodeURIComponent(path)}`, { method: 'DELETE' });
        if (currentPathRef.current === path || (isFolder && currentPathRef.current?.startsWith(path + '/'))) {
          remoteUpdateRef.current = true;
          setCurrentPath(null);
          setContent('');
        }
        await loadTree();
      },
    });
  }

  function renameCurrent() { renamePath(currentPath); }
  function deleteCurrent() { deletePath(currentPath, false); }

  async function setAsMain() {
    if (!currentPath?.endsWith('.tex')) { setToast('Select a .tex file first'); return; }
    try {
      const p = await api(`/api/projects/${projectId}`, { method: 'PUT', body: { rootFile: currentPath } });
      setProject(p);
      setToast(`“${currentPath}” is now the main file`);
    } catch (e) { setToast(e.message); }
  }

  const reloadWorkingTree = useCallback(async () => {
    await loadTree();
    if (currentPathRef.current) {
      openFile(currentPathRef.current).catch(() => {
        setCurrentPath(null);
        setContent('');
      });
    }
  }, [loadTree, openFile]);

  /* ---------- boot ---------- */

  useEffect(() => {
    (async () => {
      try {
        const user = await api('/api/auth/me');
        setMe(user);
        const p = await api(`/api/projects/${projectId}`);
        setProject(p);
        await loadTree();
        await openFile(p.rootFile).catch(() => {});
        refreshPdf();
        api(`/api/projects/${projectId}/chat`)
          .then((history) => setChatMessages(history || []))
          .catch(() => {});
      } catch (e) {
        if (e.status !== 401) alert('Failed to load project: ' + e.message);
      }
    })();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [projectId]);

  if (!project) {
    return <div className="editor-page"><div className="empty">Loading project…</div></div>;
  }

  return (
    <div className="editor-page">
      <header className="topbar">
        <Link className="btn small" href="/projects">← Projects</Link>
        <div className="brand">{project.name}</div>
        <span className="muted">main: {project.rootFile}</span>
        <div className="spacer" />
        <div className="presence" title="Online collaborators">
          {online.map((u) => (
            <span key={u} className="avatar" title={`${u} (online)`}>{u[0].toUpperCase()}</span>
          ))}
        </div>
        <span className="muted">{saveState}</span>
        <button className="btn" onClick={compileNow} disabled={compiling}>
          {compiling ? '⏳ Compiling…' : '▶ Compile'}
        </button>
        <button className="btn" onClick={() => setDrawer(drawer === 'git' ? null : 'git')}>⎇ Git</button>
        <button className="btn" onClick={() => setShareOpen(true)}>👥 Share</button>
        <button className="btn" onClick={() => setDrawer(drawer === 'chat' ? null : 'chat')}>💬 Chat</button>
        <a className="btn" href={downloadUrl(`/api/projects/${projectId}/zip`)}>⬇ ZIP</a>
      </header>

      <div className="editor-layout">
        <aside className="file-pane" style={{ width: leftWidth }}>
          <div className="pane-head">
            <span>Files</span>
            <span className="pane-tools">
              <button className="icon-btn tip" data-tip="New file" onClick={newFile}>＋📄</button>
              <button className="icon-btn tip" data-tip="New folder" onClick={newFolder}>＋📁</button>
              <label className="icon-btn tip" data-tip="Upload files" style={{ cursor: 'pointer' }}>
                📤<input type="file" multiple style={{ display: 'none' }}
                        onChange={(e) => { uploadFiles([...e.target.files]); e.target.value = ''; }} />
              </label>
            </span>
          </div>
          <FileTree
            tree={tree}
            currentPath={currentPath}
            rootFile={project.rootFile}
            onOpen={openFile}
            onRename={(node) => renamePath(node.path)}
            onDelete={(node) => deletePath(node.path, node.type === 'folder')}
            onNewInFolder={(folder) => newFileIn(folder)}
          />
        </aside>

        <div className="resizer" onPointerDown={(e) => startDrag(e, 'left')}
             title="Drag to resize" />

        <section className="code-pane">
          <div className="pane-head">
            <span className="mono">{currentPath || '—'}</span>
            <span className="pane-tools">
              <button className="icon-btn tip" data-tip="Set as main .tex file" onClick={setAsMain}>★ main</button>
              <button className="icon-btn tip" data-tip="Rename / move" onClick={renameCurrent}>✎</button>
              <button className="icon-btn tip danger" data-tip="Delete" onClick={deleteCurrent}>🗑</button>
            </span>
          </div>
          <div className="cm-wrap">
            <CodeMirror
              value={content}
              onChange={onEdit}
              theme={material}
              extensions={extensions}
              readOnly={readOnly}
              height="100%"
              basicSetup={{ lineNumbers: true, foldGutter: false, highlightActiveLine: true }}
            />
          </div>
        </section>

        <div className="resizer" onPointerDown={(e) => startDrag(e, 'right')}
             title="Drag to resize" />

        <section className="pdf-pane" style={{ width: rightWidth }}>
          <div className="pane-head">
            <span>
              <button className={`tab-mini ${outputTab === 'pdf' ? 'active' : ''}`}
                      onClick={() => setOutputTab('pdf')}>PDF</button>
              <button className={`tab-mini ${outputTab === 'log' ? 'active' : ''}`}
                      onClick={() => setOutputTab('log')}>
                Log {errCount > 0 ? `(${errCount})` : ''}
              </button>
            </span>
            <span className="pane-tools"><span className="muted">{compileState}</span></span>
          </div>
          {compileFailed && (
            <div className="stale-banner" onClick={() => setOutputTab('log')}>
              ⚠ Latest compile failed{firstError ? ` — ${firstError.message}` : ''}.
              {pdfUrl && outputTab === 'pdf' ? ' Showing the last successful build.' : ''}
              {' '}<u>See log</u>
            </div>
          )}
          {outputTab === 'pdf' ? (
            pdfUrl
              ? <iframe className="pdf-frame" src={pdfUrl} title="PDF preview" />
              : <div className="empty">No PDF yet — hit ▶ Compile</div>
          ) : (
            <pre className="log-view">{log || '(no output)'}</pre>
          )}
        </section>

        {dragging && <div className="drag-overlay" />}
      </div>

      {drawer === 'git' && (
        <GitDrawer projectId={projectId} onClose={() => setDrawer(null)}
                   onWorkingTreeChanged={reloadWorkingTree} />
      )}
      {drawer === 'chat' && (
        <ChatDrawer messages={chatMessages} myUsername={me?.username}
                    onSend={sendChat} onClose={() => setDrawer(null)} />
      )}
      {shareOpen && (
        <ShareModal projectId={projectId} myRole={myRole} onClose={() => setShareOpen(false)} />
      )}
      {dialog?.type === 'prompt' && (
        <PromptModal {...dialog} onClose={() => setDialog(null)} />
      )}
      {dialog?.type === 'confirm' && (
        <ConfirmModal {...dialog} onClose={() => setDialog(null)} />
      )}
      {toast && <div className="toast" onClick={() => setToast('')}>{toast}</div>}
    </div>
  );
}
