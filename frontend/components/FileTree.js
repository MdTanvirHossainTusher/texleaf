'use client';

function Node({ node, depth, currentPath, rootFile, onOpen }) {
  const isFolder = node.type === 'folder';
  const icon = isFolder ? '📁'
    : node.name.endsWith('.tex') ? '📄'
    : node.name.endsWith('.bib') ? '📚'
    : /\.(png|jpe?g|gif|svg)$/i.test(node.name) ? '🖼' : '📃';

  return (
    <>
      <div
        className={`tree-row ${node.path === currentPath ? 'active' : ''}`}
        style={{ paddingLeft: 10 + depth * 14 }}
        onClick={() => !isFolder && onOpen(node.path)}
      >
        <span className="tree-icon">{icon}</span>
        {node.name}
        {node.path === rootFile && <span className="badge" style={{ marginLeft: 6 }}>main</span>}
      </div>
      {isFolder && (node.children || []).map((child) => (
        <Node key={child.path} node={child} depth={depth + 1}
              currentPath={currentPath} rootFile={rootFile} onOpen={onOpen} />
      ))}
    </>
  );
}

export default function FileTree({ tree, currentPath, rootFile, onOpen }) {
  return (
    <div className="file-tree">
      {tree.map((node) => (
        <Node key={node.path} node={node} depth={0}
              currentPath={currentPath} rootFile={rootFile} onOpen={onOpen} />
      ))}
    </div>
  );
}
