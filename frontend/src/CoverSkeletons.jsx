function CoverSkeletons({ count, className }) {
  return (
    <div className={className} role="status" aria-label="A carregar">
      {Array.from({ length: count }, (_, index) => (
        <div key={index} className="skeleton">
          <div className="cover" />
          <div className="skeleton-line" />
        </div>
      ))}
    </div>
  );
}

export default CoverSkeletons;
