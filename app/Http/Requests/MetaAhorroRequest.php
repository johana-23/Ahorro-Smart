<?php

namespace App\Http\Requests;

use Illuminate\Foundation\Http\FormRequest;

class MetaAhorroRequest extends FormRequest
{
    public function authorize(): bool { return true; }

    protected function prepareForValidation(): void
    {
        foreach (['monto_objetivo', 'monto_inicial'] as $campo) {
            if (is_string($this->input($campo))) $this->merge([$campo => str_replace(',', '.', trim($this->input($campo)))]);
        }
    }

    public function rules(): array
    {
        $importe = ['string', 'regex:/\A[0-9]{1,10}(?:\.[0-9]{1,2})?\z/', 'numeric'];
        $crear = $this->isMethod('POST');
        return [
            'nombre_meta' => ['required', 'string', 'max:100'],
            'monto_objetivo' => ['required', ...$importe, 'min:0.01'],
            'plazo_meses' => ['required', 'integer', 'min:1', 'max:120'],
            'monto_inicial' => $crear ? ['nullable', ...$importe, 'min:0', 'lte:monto_objetivo'] : ['prohibited'],
            'clave_idempotencia' => $crear ? ['required', 'uuid'] : ['prohibited'],
            'imagen' => $crear ? self::reglasImagen(false) : ['prohibited'],
        ];
    }

    public static function reglasImagen(bool $obligatoria = true): array
    {
        return [$obligatoria ? 'required' : 'nullable', 'image', 'mimes:jpg,jpeg,png,webp', 'max:2048'];
    }

    public function payload(): array
    {
        $d = $this->validated();
        $datos = ['nombreMeta' => $d['nombre_meta'], 'montoObjetivo' => $d['monto_objetivo'], 'plazoMeses' => (int)$d['plazo_meses']];
        if ($this->isMethod('POST')) {
            $datos['montoInicial'] = $d['monto_inicial'] ?? '0';
            $datos['claveIdempotencia'] = $d['clave_idempotencia'];
        }
        return $datos;
    }

    public function messages(): array
    {
        return [
            'nombre_meta.required' => 'Dale un nombre a tu meta.',
            'monto_objetivo.min' => 'El monto objetivo debe ser mayor a cero.',
            'monto_objetivo.regex' => 'Usa máximo 10 enteros y 2 decimales, sin separadores de miles.',
            'monto_inicial.lte' => 'El ahorro inicial no puede superar el objetivo.',
            'monto_inicial.regex' => 'Usa máximo 10 enteros y 2 decimales.',
            'plazo_meses.between' => 'El plazo debe ser de 1 a 120 meses.',
            'imagen.image' => 'El archivo debe ser una imagen.',
            'imagen.mimes' => 'La imagen debe ser JPG, PNG o WEBP.',
            'imagen.max' => 'La imagen no puede pesar más de 2 MB.',
        ];
    }
}
