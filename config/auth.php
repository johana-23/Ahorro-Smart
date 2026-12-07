<?php

return [
    // La identidad operativa se verifica exclusivamente en spring.auth.
    // Este guard neutro permite al framework consultar un usuario anónimo
    // sin activar Eloquent ni considerar autenticada una sesión no verificada.
    'defaults' => ['guard' => 'web', 'passwords' => 'disabled'],
    'guards' => ['web' => ['driver' => 'presentation-only']],
    'providers' => [],
    'passwords' => [],
    'password_timeout' => 10800,
];
