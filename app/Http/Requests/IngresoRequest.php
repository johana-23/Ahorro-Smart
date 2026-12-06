<?php
namespace App\Http\Requests;
use Illuminate\Foundation\Http\FormRequest;

class IngresoRequest extends FormRequest
{
    public function authorize(): bool { return true; }

    protected function prepareForValidation(): void
    {
        if (is_string($this->input('monto'))) $this->merge(['monto' => str_replace(',', '.', trim($this->input('monto')))]);
    }

    public function rules(): array
    {
        $hora = ['required', 'string', 'regex:/\A(?:[01]\d|2[0-3]):[0-5]\d(?::[0-5]\d(?:\.\d{1,6})?)?\z/'];
        if ($this->isMethod('PUT') && $this->input('aclarar_hora') === '1') {
            return ['aclarar_hora' => ['required', 'in:1'], 'hora_ingreso' => $hora];
        }
        $rules = [
            'aclarar_hora' => ['prohibited'],
            'monto' => ['required', 'string', 'regex:/\A[0-9]{1,10}(?:\.[0-9]{1,2})?\z/', 'numeric', 'min:0.01'],
            'fecha_ingreso' => ['required', 'date_format:Y-m-d', 'after_or_equal:1000-01-01'],
            'hora_ingreso' => $hora,
            'descripcion' => ['required', 'string', 'max:200'],
            'origen_ingreso' => ['required', 'string', 'max:100'],
        ];
        $rules['clave_idempotencia'] = $this->isMethod('POST') ? ['required', 'uuid'] : ['prohibited'];
        return $rules;
    }

    public function withValidator($validator): void
    {
        $validator->after(function ($v) {
            if ($v->errors()->isNotEmpty() || $this->input('aclarar_hora') === '1') return;
            $momento = \Illuminate\Support\Carbon::parse($this->input('fecha_ingreso').' '.$this->input('hora_ingreso'), 'America/Bogota');
            if ($momento->isFuture()) $v->errors()->add('hora_ingreso', 'La fecha y hora no pueden ser futuras.');
        });
    }

    public function payload(): array
    {
        $d=$this->validated();
        if (isset($d['aclarar_hora'])) return ['horaIngreso' => $d['hora_ingreso']];
        $datos = ['monto' => $d['monto'], 'fechaIngreso' => $d['fecha_ingreso'], 'horaIngreso' => $d['hora_ingreso'],
            'descripcion' => $d['descripcion'], 'origenIngreso' => $d['origen_ingreso'],];
        if ($this->isMethod('POST')) $datos['claveIdempotencia'] = $d['clave_idempotencia'];
        return $datos;
    }

    public function messages(): array
    {
        return ['required'=>'El campo :attribute es obligatorio.', 'monto.regex'=>'El monto debe tener máximo 10 enteros y 2 decimales, sin separadores de miles.',
            'monto.min'=>'El monto debe ser mayor a cero.', 'hora_ingreso.regex'=>'Usa una hora válida HH:mm o HH:mm:ss, con hasta seis decimales de segundo.',
            'fecha_ingreso.date_format'=>'La fecha no es válida.', 'uuid'=>'La clave de registro no es válida.'];
    }
}
