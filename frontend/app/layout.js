import './globals.css';

export const metadata = {
  title: 'TeXleaf — Collaborative LaTeX Editor',
  description: 'Write LaTeX together, compile to PDF, version with Git.'
};

export default function RootLayout({ children }) {
  return (
    <html lang="en">
      <body>{children}</body>
    </html>
  );
}
