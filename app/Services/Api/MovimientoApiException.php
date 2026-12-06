<?php
namespace App\Services\Api;

use RuntimeException;

final class MovimientoApiException extends RuntimeException
{
    public function __construct(public readonly int $status, public readonly string $codigo, string $mensaje)
    {
        parent::__construct($mensaje);
    }
}
