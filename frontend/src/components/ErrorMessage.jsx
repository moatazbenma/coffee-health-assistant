export default function ErrorMessage({ error, onRetry }) {
  if (!error) return null;
  const message = error.message || 'Something went wrong.';
  return (
    <div className="alert alert-error" role="alert">
      <span>{message}</span>
      {onRetry && (
        <button type="button" className="btn btn-small" onClick={onRetry}>
          Retry
        </button>
      )}
    </div>
  );
}
