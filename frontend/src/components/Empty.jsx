export default function Empty({ text = 'Nothing here yet.', children }) {
  return (
    <div className="empty">
      <p>{text}</p>
      {children}
    </div>
  );
}
