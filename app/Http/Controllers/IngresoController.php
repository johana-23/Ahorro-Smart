<?php
namespace App\Http\Controllers;
use App\Http\Requests\IngresoRequest;

class IngresoController extends MovimientoBaseController
{
    protected string $tipo = 'ingresos';
    public function store(IngresoRequest $request) { return $this->guardar($request, $request->payload()); }
    public function update(IngresoRequest $request, int $id) { return $this->guardar($request, $request->payload(), $id); }
}
