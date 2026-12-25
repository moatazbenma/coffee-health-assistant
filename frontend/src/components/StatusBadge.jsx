// Colored badge for order and payment statuses.
const CLASS = {
  PENDING: 'badge-amber',
  PAID: 'badge-green',
  FAILED: 'badge-red',
  EXPIRED: 'badge-grey',
  CREATED: 'badge-blue',
  PREPARING: 'badge-amber',
  COMPLETED: 'badge-green',
  CANCELLED: 'badge-grey',
};

export default function StatusBadge({ status, prefix }) {
  if (!status) return null;
  return (
    <span className={'badge ' + (CLASS[status] || '')}>
      {prefix ? prefix + ': ' : ''}
      {status}
    </span>
  );
}
