<?php

return [
    'default' => 'sync',
    'connections' => [
        'sync' => ['driver' => 'sync'],
    ],
    // No se utilizan lotes persistentes ni tablas de trabajos de Laravel.
    'batching' => [
        'database' => 'disabled',
        'table' => 'job_batches',
    ],
    'failed' => [
        'driver' => 'null',
        'database' => 'disabled',
        'table' => 'failed_jobs',
    ],
];
