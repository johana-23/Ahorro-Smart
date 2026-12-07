<?php

use Illuminate\Support\Str;

return [
    // Almacenamiento local; array únicamente para pruebas aisladas.
    'default' => env('APP_ENV') === 'testing' ? 'array' : 'file',
    'stores' => [
        'array' => [
            'driver' => 'array',
            'serialize' => false,
        ],
        'file' => [
            'driver' => 'file',
            'path' => storage_path('framework/cache/data'),
            'lock_path' => storage_path('framework/cache/data'),
        ],
    ],
    'prefix' => env('CACHE_PREFIX', Str::slug((string) env('APP_NAME', 'laravel')).'-cache-'),
    'serializable_classes' => false,
];
