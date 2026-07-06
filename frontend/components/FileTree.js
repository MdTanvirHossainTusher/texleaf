'use client';

import { useState } from 'react';

function iconFor(node) {
  if (node.type === 'folder') return '📁';
  const n = node.name.toLowerCase();
  if (n.endsWith('.tex')) return '📄';
  if (n.endsWith('.bib')) return '📚';
  if (/\.(png|jpe?g|gif|svg|pdf)$/i.test(n)) return '🖼';
  return '📃';
}

function Nodes({ nodes, depth, collapsed, toggle, currentPath, rootFile,
                 onOpen, onRename, onDelete, onNewInFolder }) {
  return nodes.map((node) => {
    const isFolder = node.type === 'folder';
    const isCollapsed = collapsed.has(node.path);
    return (
      <div key={node.path}>
        <div
          className={`tree-row ${node.path === currentPath ? 'active' : ''}`}
          style={{ paddingLeft: 6 + depth * 13 }}
          onClick={() => (isFolder ? toggle(node.path) : onOpen(node.path))}
        >
          <span className="tree-caret">{isFolder ? (isCollapsed ? '▸' : '▾') : ''}</span>
          <span className="tree-icon">{iconFor(node)}</span>
          <span className="tree-name">{node.name}</span>
          {node.path === rootFile && <span className="badge">main</span>}

          <span className="tree-actions" onClick={(e) => e.stopPropagation()}>
            {isFolder && (
              <button className="row-act tip tip-left" data-tip="New file here"
                      onClick={() => onNewInFolder(node.path)}>＋</button>
            )}
            <button className="row-act tip tip-left" data-tip="Rename / move"
                    onClick={() => onRename(node)}>✎</button>
            <button className="row-act tip tip-left danger" data-tip={`Delete ${isFolder ? 'folder' : 'file'}`}
                    onClick={() => onDelete(node)}>🗑</button>
          </span>
        </div>

        {isFolder && !isCollapsed && (
          <Nodes
            nodes={node.children || []} depth={depth + 1}
            collapsed={collapsed} toggle={toggle}
            currentPath={currentPath} rootFile={rootFile}
            onOpen={onOpen} onRename={onRename} onDelete={onDelete} onNewInFolder={onNewInFolder}
          />
        )}
      </div>
    );
  });
}

export default function FileTree({ tree, currentPath, rootFile, onOpen, onRename, onDelete, onNewInFolder }) {
  const [collapsed, setCollapsed] = useState(new Set());

  const toggle = (path) =>
    setCollapsed((prev) => {
      const next = new Set(prev);
      if (next.has(path)) next.delete(path);
      else next.add(path);
      return next;
    });

  return (
    <div className="file-tree">
      <Nodes
        nodes={tree} depth={0} collapsed={collapsed} toggle={toggle}
        currentPath={currentPath} rootFile={rootFile}
        onOpen={onOpen} onRename={onRename} onDelete={onDelete} onNewInFolder={onNewInFolder}
      />
    </div>
  );
}
