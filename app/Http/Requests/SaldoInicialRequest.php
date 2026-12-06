<?php

namespace App\Http\Requests;

use Illuminate\Foundation\Http\FormRequest;

class SaldoInicialRequest extends FormRequest
{
    public function authorize(): bool
    {
        return true; // Las rutas requieren spring.auth.
    }

    public function rules(): array
    {
        $reglas = ['monto' => ['required', 'numeric', 'regex:/\A[0-9]{1,10}(?:\.[0-9]{1,2})?\z/', 'min:0', 'max:9999999999.99']];
        if ($this->routeIs('perfil.saldo.ajustar')) {
            $reglas['motivo'] = ['required', 'string', 'max:255'];
            $reglas['clave_idempotencia'] = ['required', 'string', 'regex:/\A[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}\z/'];
        }
        return $reglas;
    }

    public function messages(): array
    {
        return [
            'monto.*' => 'Ingresa un monto entre 0 y 9.999.999.999,99 COP, con máximo dos decimales.',
            'motivo.*' => 'Indica el motivo del ajuste (máximo 255 caracteres).',
            'clave_idempotencia.*' => 'La referencia de la operación no es válida. Vuelve a cargar el formulario.',
        ];
    }
}
