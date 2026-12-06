<?php

use App\Http\Controllers\AuthController;
use App\Http\Controllers\PerfilController;
use App\Http\Controllers\SaldoInicialController;
use App\Http\Controllers\DashboardController;
use App\Http\Controllers\IngresoController;
use App\Http\Controllers\MovimientoController;
use App\Http\Controllers\GastoController;
use App\Http\Controllers\MetaAhorroController;
use App\Http\Controllers\NotificacionController;
use App\Http\Controllers\HistorialController;
use App\Http\Controllers\ReporteController;
use App\Http\Controllers\PasswordResetController;

use Illuminate\Support\Facades\Route;

Route::get('/', function () {
    return view('landing');
});

Route::get('/login', [AuthController::class, 'showLogin'])->name('login');
Route::post('/login', [AuthController::class, 'login'])->block(30, 30);

Route::get('/register', [AuthController::class, 'showRegister'])->name('register');
Route::post('/register', [AuthController::class, 'register']);

Route::get('/forgot-password', [PasswordResetController::class, 'showForgotForm'])->name('password.request');
Route::post('/forgot-password', [PasswordResetController::class, 'sendResetLink'])->name('password.email');

Route::get('/reset-password/{token}', [PasswordResetController::class, 'showResetForm'])->name('password.reset');
Route::post('/reset-password', [PasswordResetController::class, 'resetPassword'])->name('password.update');

Route::post('/logout', [AuthController::class, 'logout'])->name('logout')->block(30, 30);

// Sesión de Auth independiente de Eloquent.
Route::get('/auth/session', function () {
    return response()->view('auth.session')->header('Cache-Control', 'no-store');
})->middleware('spring.auth')->name('auth.session')->block(30, 30);

// Dashboard: utiliza la autenticación de Spring Boot.
Route::get('/dashboard', [DashboardController::class, 'index'])
    ->middleware('spring.auth')
    ->name('dashboard')->block(30, 30);

// Perfil: únicamente la API de Spring Boot consulta y modifica los datos.
Route::get('/perfil', [PerfilController::class, 'edit'])
    ->middleware('spring.auth')->name('perfil.edit')->block(60, 60);
Route::post('/perfil', [PerfilController::class, 'update'])
    ->middleware('spring.auth')->name('perfil.update')->block(60, 60);

// Saldo inicial: sección independiente del Perfil, con operaciones de escritura separadas.
Route::middleware('spring.auth')->prefix('perfil/saldo-inicial')->name('perfil.saldo.')->group(function () {
    Route::get('/', [SaldoInicialController::class, 'edit'])->name('edit')->block(90, 90);
    Route::post('/', [SaldoInicialController::class, 'registrar'])->name('registrar')->block(90, 90);
    Route::post('/ajustes', [SaldoInicialController::class, 'ajustar'])->name('ajustar')->block(90, 90);
});

// Movimientos: las rutas web solo consumen Spring Boot, con bloqueo de sesión.
Route::middleware('spring.auth')->group(function () {
    Route::get('/movimientos', [MovimientoController::class, 'index'])->name('movimientos.index')->block(90, 90);
    foreach (['ingresos' => IngresoController::class, 'gastos' => GastoController::class] as $modulo => $controller) {
        Route::get('/'.$modulo, [$controller, 'index'])->name($modulo.'.index')->block(90, 90);
        Route::get('/'.$modulo.'/create', [$controller, 'create'])->name($modulo.'.create')->block(90, 90);
        Route::post('/'.$modulo, [$controller, 'store'])->name($modulo.'.store')->block(90, 90);
        Route::get('/'.$modulo.'/{id}/edit', [$controller, 'edit'])->where('id', '[0-9]{1,10}')->name($modulo.'.edit')->block(90, 90);
        Route::put('/'.$modulo.'/{id}', [$controller, 'update'])->where('id', '[0-9]{1,10}')->name($modulo.'.update')->block(90, 90);
        Route::delete('/'.$modulo.'/{id}', [$controller, 'destroy'])->where('id', '[0-9]{1,10}')->name($modulo.'.destroy')->block(90, 90);
    }
});

// Los módulos legados se conservan bloqueados durante la transición.
Route::middleware([\App\Http\Middleware\BlockLegacyModules::class])
    ->withoutMiddleware([\Illuminate\Routing\Middleware\SubstituteBindings::class])
    ->group(function () {

        Route::resource('metas', MetaAhorroController::class)->except(['edit', 'update']);
        Route::post('/metas/{meta}/aportar', [MetaAhorroController::class, 'aportar'])->name('metas.aportar');

        Route::get('/notificaciones', [NotificacionController::class, 'index'])->name('notificaciones.index');
        Route::post('/notificaciones/{notificacion}/leida', [NotificacionController::class, 'marcarLeida'])->name('notificaciones.leida');

        Route::get('/historial', [HistorialController::class, 'index'])->name('historial.index');
        Route::get('/reportes', [ReporteController::class, 'index'])->name('reportes.index');

    });
