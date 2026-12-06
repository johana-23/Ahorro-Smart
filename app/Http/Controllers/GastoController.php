<?php
namespace App\Http\Controllers;
use App\Http\Requests\GastoRequest;

class GastoController extends MovimientoBaseController
{
    protected string $tipo = 'gastos';
    public function store(GastoRequest $request) { return $this->guardar($request, $request->payload()); }
    public function update(GastoRequest $request, int $id) { return $this->guardar($request, $request->payload(), $id); }
}
