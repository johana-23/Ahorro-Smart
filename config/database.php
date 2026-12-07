<?php

return [
    // Laravel no tiene conexiones SQL. La persistencia pertenece a Spring Boot.
    // No leer DB_CONNECTION, DB_URL ni credenciales del entorno web.
    'default' => 'disabled',
    'connections' => [],
    'migrations' => [
        'table' => 'migrations',
        'update_date_on_publish' => true,
    ],
    'redis' => [],
];
