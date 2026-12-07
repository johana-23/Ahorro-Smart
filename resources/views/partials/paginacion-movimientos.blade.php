@if ($paginador->hasPages() || $paginador->currentPage() > 1)
  <nav class="paginacion-simple" aria-label="{{ $etiquetaPaginacion ?? 'Paginación de movimientos' }}">
    @if (!$paginador->onFirstPage())
      <a class="btn-secundario" href="{{ $paginador->url(1) }}">Primera</a>
      <a class="btn-secundario" rel="prev" href="{{ $paginador->previousPageUrl() }}">Anterior</a>
    @endif
    <span class="pagina-actual">Página {{ $paginador->currentPage() }} de {{ $paginador->lastPage() }}</span>
    @if ($paginador->hasMorePages())
      <a class="btn-secundario" rel="next" href="{{ $paginador->nextPageUrl() }}">Siguiente</a>
      <a class="btn-secundario" href="{{ $paginador->url($paginador->lastPage()) }}">Última</a>
    @endif
  </nav>
@endif
