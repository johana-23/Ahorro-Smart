<?php

namespace App\Http\Requests;

use Illuminate\Foundation\Http\FormRequest;

class PerfilRequest extends FormRequest
{
    public function authorize(): bool
    {
        return true; // La ruta exige la identidad validada por spring.auth.
    }

    public function rules(): array
    {
        $importe = ['required', 'numeric', 'regex:/\A[0-9]{1,10}(?:\.[0-9]{1,2})?\z/', 'min:0', 'max:9999999999.99'];
        return [
            'nombre' => ['required', 'string', 'min:4', 'max:100'],
            'ingresos_aproximados' => $importe,
            'gastos_mensuales' => $importe,
            'compromisos_mensuales' => array_merge(['sometimes', 'nullable'], array_slice($importe, 1)),
        ];
    }

    public function messages(): array
    {
        return [
            'nombre.required' => 'Ingresa tu nombre completo.',
            'nombre.string' => 'El nombre debe ser texto.',
            'nombre.min' => 'El nombre debe tener al menos 4 caracteres.',
            'nombre.max' => 'El nombre debe tener máximo 100 caracteres.',
            'ingresos_aproximados.*' => 'Ingresa un importe de ingresos entre 0 y 9.999.999.999,99 COP, con máximo dos decimales.',
            'gastos_mensuales.*' => 'Ingresa un importe de gastos entre 0 y 9.999.999.999,99 COP, con máximo dos decimales.',
            'compromisos_mensuales.*' => 'Ingresa compromisos entre 0 y 9.999.999.999,99 COP, con máximo dos decimales.',
        ];
    }
}
