<?php

use Illuminate\Support\Str;

return [



    'driver' => env('APP_ENV') === 'testing' ? 'array' : 'file',

    // Serializa solicitudes de una sesión para evitar renovar dos veces el mismo refresh token.
    'block' => true,
    'block_store' => env('APP_ENV') === 'testing' ? 'array' : 'file',
    'block_lock_seconds' => 30,
    'block_wait_seconds' => 30,



    'lifetime' => (int) env('SESSION_LIFETIME', 120),

    'expire_on_close' => env('SESSION_EXPIRE_ON_CLOSE', false),

  

    'encrypt' => true,

   

    'files' => storage_path('framework/sessions'),


    'connection' => null,


    'table' => env('SESSION_TABLE', 'sessions'),


    'store' => null,

 

    'lottery' => [2, 100],

  

    'cookie' => env(
        'SESSION_COOKIE',
        Str::slug((string) env('APP_NAME', 'laravel')).'-session'
    ),

  

    'path' => env('SESSION_PATH', '/'),

    

    'domain' => env('SESSION_DOMAIN'),

  
    'secure' => env('SESSION_SECURE_COOKIE'),

   

    'http_only' => true,

   

    'same_site' => env('SESSION_SAME_SITE', 'lax'),

  

    'partitioned' => env('SESSION_PARTITIONED_COOKIE', false),

  

    'serialization' => 'json',

];
