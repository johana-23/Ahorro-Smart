<?php

use App\Http\Controllers\AuthController;
use App\Http\Controllers\PerfilController;
use App\Http\Controllers\SaldoInicialController;
use App\Http\Controllers\DashboardController;
use App\Http\Controllers\IngresoController;
use App\Http\Controllers\MovimientoController;
use App\Http\Controllers\GastoController;
use App\Http\Controllers\MetaAhorroController;
use App\Http\Controllers\PlanAhorroController;
use App\Http\Controllers\SimulacionAhorroController;
use App\Http\Controllers\AporteMetaController;
use App\Http\Controllers\NotificacionController;
use App\Http\Controllers\AnalisisFinancieroController;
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

// Metas: operaciones financieras a través de Spring Boot; sin eliminación física.
Route::middleware('spring.auth')->prefix('metas')->name('metas.')->group(function () {
    Route::get('/', [MetaAhorroController::class, 'index'])->name('index')->block(90, 90);
    Route::get('/create', [MetaAhorroController::class, 'create'])->name('create')->block(90, 90);
    Route::post('/', [MetaAhorroController::class, 'store'])->name('store')->block(90, 90);
    Route::get('/{id}', [MetaAhorroController::class, 'show'])->where('id', '[0-9]{1,10}')->name('show')->block(90, 90);
    Route::get('/{id}/edit', [MetaAhorroController::class, 'edit'])->where('id', '[0-9]{1,10}')->name('edit')->block(90, 90);
    Route::put('/{id}', [MetaAhorroController::class, 'update'])->where('id', '[0-9]{1,10}')->name('update')->block(90, 90);
    Route::get('/{id}/imagen', [MetaAhorroController::class, 'imagen'])->where('id', '[0-9]{1,10}')->name('imagen')->block(90, 90);
    Route::post('/{id}/imagen', [MetaAhorroController::class, 'guardarImagen'])->where('id', '[0-9]{1,10}')->name('imagen.guardar')->block(90, 90);
    Route::get('/{id}/aportes', [AporteMetaController::class, 'index'])->where('id', '[0-9]{1,10}')->name('aportes.index')->block(90, 90);
    Route::post('/{id}/aportar', [AporteMetaController::class, 'aportar'])->where('id', '[0-9]{1,10}')->name('aportar')->block(90, 90);
    Route::post('/{id}/cancelacion', [AporteMetaController::class, 'cancelar'])->where('id', '[0-9]{1,10}')->name('cancelar')->block(90, 90);
    Route::post('/{id}/devoluciones', [AporteMetaController::class, 'devolver'])->where('id', '[0-9]{1,10}')->name('aportes.devolver')->block(90, 90);
    Route::post('/{id}/ajustes-ahorro-inicial', [AporteMetaController::class, 'ajustar'])->where('id', '[0-9]{1,10}')->name('aportes.ajustar')->block(90, 90);
    Route::post('/{id}/aportes/{aporte}/reversion', [AporteMetaController::class, 'revertir'])->where(['id'=>'[0-9]{1,10}', 'aporte'=>'[0-9]{1,19}'])->name('aportes.revertir')->block(90, 90);
    Route::post('/{id}/aportes/{aporte}/compensacion', [AporteMetaController::class, 'compensar'])->where(['id'=>'[0-9]{1,10}', 'aporte'=>'[0-9]{1,19}'])->name('aportes.compensar')->block(90, 90);
    Route::post('/{id}/aportes/reintentar', [AporteMetaController::class, 'reintentar'])->where('id', '[0-9]{1,10}')->name('aportes.reintentar')->block(90, 90);
});

// Planes: propuestas y cuotas son planificación, no movimientos de dinero.
Route::middleware('spring.auth')->group(function () {
    Route::get('/metas/{id}/planes', [PlanAhorroController::class, 'index'])->where('id', '[0-9]{1,10}')->name('metas.planes.index')->block(90, 90);
    Route::post('/metas/{id}/planes/propuesta', [PlanAhorroController::class, 'proponer'])->where('id', '[0-9]{1,10}')->name('metas.planes.propuesta')->block(90, 90);
    Route::post('/metas/{id}/planes', [PlanAhorroController::class, 'confirmar'])->where('id', '[0-9]{1,10}')->name('metas.planes.confirmar')->block(90, 90);
    Route::get('/planes/{plan}', [PlanAhorroController::class, 'detalle'])->where('plan', '[0-9]{1,19}')->name('planes.detalle')->block(90, 90);
    Route::post('/planes/{plan}/pausa', [PlanAhorroController::class, 'pausar'])->where('plan', '[0-9]{1,19}')->name('planes.pausa')->block(90, 90);
    Route::post('/planes/{plan}/finalizacion', [PlanAhorroController::class, 'finalizar'])->where('plan', '[0-9]{1,19}')->name('planes.finalizacion')->block(90, 90);
});

// Proyecciones y simulaciones: solo consultas autenticadas, sin confirmar planes.
Route::middleware('spring.auth')->group(function () {
    Route::get('/metas/{id}/simulacion', [SimulacionAhorroController::class, 'index'])->where('id', '[0-9]{1,10}')->name('metas.simulacion.index')->block(90, 90);
    Route::post('/metas/{id}/simulacion', [SimulacionAhorroController::class, 'simular'])->where('id', '[0-9]{1,10}')->name('metas.simulacion.comparar')->block(90, 90);
});

// Notificaciones: acceso exclusivo mediante API REST autenticada.
Route::middleware('spring.auth')->prefix('notificaciones')->name('notificaciones.')->group(function () {
    Route::get('/', [NotificacionController::class, 'index'])->name('index')->block(90, 90);
    Route::post('/{id}/leida', [NotificacionController::class, 'marcarLeida'])->where('id', '[0-9]{1,10}')->name('leida')->block(90, 90);
    Route::post('/preferencias', [NotificacionController::class, 'actualizarPreferencias'])->name('preferencias')->block(90, 90);
});

// Análisis financiero: consulta autenticada, sin escrituras ni consumo de IA.
Route::get('/analisis-financiero', [AnalisisFinancieroController::class, 'index'])
    ->middleware('spring.auth')->name('analisis.index')->block(90, 90);

// Historial: consulta autenticada mediante Spring Boot, sin acceso a Eloquent.
Route::get('/historial', [HistorialController::class, 'index'])
    ->middleware('spring.auth')->name('historial.index')->block(90, 90);

// Reportes: consulta autenticada de indicadores calculados por Spring Boot.
Route::get('/reportes', [ReporteController::class, 'index'])
    ->middleware('spring.auth')->name('reportes.index')->block(90, 90);

// Descargas privadas: filtros efectivos, sin paginación en la exportación.
Route::middleware('spring.auth')->group(function () {
    Route::get('/historial/exportar/{formato}', [\App\Http\Controllers\ExportacionFinancieraController::class, 'historial'])
        ->whereIn('formato', ['pdf','xlsx'])->name('historial.exportar')->block(90,90);
    Route::get('/reportes/exportar/{formato}', [\App\Http\Controllers\ExportacionFinancieraController::class, 'reportes'])
        ->whereIn('formato', ['pdf','xlsx'])->name('reportes.exportar')->block(90,90);
});

// Las operaciones legadas no admitidas se conservan bloqueadas.
Route::middleware([\App\Http\Middleware\BlockLegacyModules::class])
    ->withoutMiddleware([\Illuminate\Routing\Middleware\SubstituteBindings::class])
    ->group(function () {

        Route::delete('/metas/{meta}', fn () => abort(503))->name('metas.destroy');


    });
