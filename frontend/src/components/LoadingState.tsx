/** Spinner centralizado na área de conteúdo; o texto fica só para leitores de tela. */
export function LoadingState({ label = "Carregando" }: { label?: string }) {
  return (
    <div className="loading-state" role="status">
      <span className="mq-spinner loading-state__spinner" aria-hidden="true" />
      <span className="sr">{label}</span>
    </div>
  );
}
