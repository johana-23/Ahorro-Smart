<?php

namespace Tests\Feature;

use Illuminate\Support\Facades\Http;
use Tests\TestCase;

class DashboardIntegrationTest extends TestCase
{
    protected function setUp(): void
    {
        parent::setUp();
        config(['services.smart_ahorro_api.url' => 'http://127.0.0.1:8080', 'session.block_store' => 'array']);
        Http::preventStrayRequests();
    }
    private function sesion(bool $expired = false): array
    {
        return ['spring_auth' => ['user_id' => 123, 'access_token' => 'access-prueba',
            'refresh_token' => str_repeat('a',43), 'expires_at' => time()+($expired?-1:500), 'refresh_expires_at' => time()+3600]];
    }
    private function datos(): array
    {
        return ['nombreUsuario'=>'Usuario de prueba', 'perfil'=>['ingresosAproximados'=>2000000,'gastosMensuales'=>1200000,
            'dineroBolsilloEstimado'=>800000,'saldoActual'=>550000,'fechaReferencia'=>'2026-11-01','ahorroReservado'=>310000],
            'semaforo'=>['color'=>'indeterminado','mensaje'=>'Información insuficiente','inicio'=>'2026-08-01','fin'=>'2026-10-31','reserva'=>310000,'gastoTotalReferencia'=>200000,'gastoMensualPromedio'=>null,'mesesCubiertos'=>null,'mesesConGastos'=>2,
                'mesesReferencia'=>[['inicio'=>'2026-08-01','fin'=>'2026-08-31','gastos'=>100000],['inicio'=>'2026-09-01','fin'=>'2026-09-30','gastos'=>100000],['inicio'=>'2026-10-01','fin'=>'2026-10-31','gastos'=>0]]],
            'planta'=>['emoji'=>'🪴','estadoPlanta'=>'sin_aportes','mensaje'=>'Registra tu primer aporte','ultimoAporteValido'=>null,'consultadoEn'=>'2026-11-30T12:00:00','proximoCambioEn'=>null,'milisegundosHastaProximoCambio'=>null,'zonaHoraria'=>'America/Bogota','metasActivas'=>1],
            'analisis'=>['inicio'=>'2026-11-01','fin'=>'2026-11-30','ingresos_mes'=>300000,'gastos_mes'=>100000,'balance_mes'=>200000],
            'metas'=>[['nombreMeta'=>'Meta de prueba','estadoMeta'=>'en_progreso','montoActual'=>100,'montoObjetivo'=>1000,'progreso'=>33]],
            'movimientos'=>[['tipo'=>'Ingreso','descripcion'=>'Pago','monto'=>300000,'fecha'=>'2026-11-10']],
             'recomendacion'=>'Texto anterior que no debe mostrarse','notificacionesNuevas'=>2,
            'resumenMensual'=>['usuarioId'=>123,'moneda'=>'COP','zonaHoraria'=>'America/Bogota','inicio'=>'2026-11-01','fin'=>'2026-11-30',
                'cortePeriodo'=>'2026-11-30T12:00:00','incluyeDiaEnCurso'=>true,'ingresos'=>300000,'gastos'=>100000,'balance'=>200000,
                'cantidadIngresos'=>1,'cantidadGastos'=>1,'estadoDatos'=>'CON_MOVIMIENTOS',
                'contextoActual'=>['consultadoEn'=>'2026-11-30T12:00:00','capacidadAhorro'=>['estado'=>'POSITIVA','capacidadMensual'=>700000],
                    'saldoDisponible'=>550000,'fechaReferenciaSaldo'=>'2026-11-01']],
            'recomendaciones'=>['fuente'=>'REGLAS_INTERNAS','moneda'=>'COP','inicio'=>'2026-11-01','fin'=>'2026-11-30',
                'cortePeriodo'=>'2026-11-30T12:00:00','advertencias'=>['Resultados basados en registros.'],
                'recomendaciones'=>[['codigo'=>'EVALUAR_EXCEDENTE_REGISTRADO','prioridad'=>'INFORMATIVA','titulo'=>'Revisa tu presupuesto',
                    'accion'=>'Consulta tus compromisos.','explicacion'=>'El resultado no es saldo adicional.',
                    'evidencias'=>[['indicador'=>'balance','valor'=>200000,'unidad'=>'COP']]]]]];
    }
    private function fakeDashboard(mixed $payload, int $status = 200): void
    {
        // Cada escenario necesita su propia simulación, sin respuestas anteriores.
        Http::swap(new \Illuminate\Http\Client\Factory($this->app['events']));
        Http::preventStrayRequests();
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()), '*/api/v1/dashboard'=>Http::response($payload,$status)]);
    }
    public function test_dashboard_requires_session(): void
    {
        $this->get('/dashboard')->assertRedirect(route('login'));
        Http::assertNothingSent();
    }
    public function test_dashboard_presents_api_data_without_recalculating(): void
    {
        $this->fakeDashboard($this->datos());
        $response = $this->withSession($this->sesion())->get('/dashboard')->assertOk()
            ->assertSee('Usuario de prueba')->assertSee('Saldo disponible')->assertSee('550.000,00')
            ->assertDontSee('Dinero de bolsillo')->assertDontSee('800.000,00')
            ->assertSee('Ahorro reservado en metas')->assertSee('310.000,00')
            ->assertSeeTextInOrder(['Ingresos', '$300.000,00', 'Gastos', '$100.000,00', 'Resultado del mes', '$200.000,00'])
            ->assertSee('No es un saldo adicional.')
            ->assertSee('Del 1 al 30 de noviembre de 2026')
            ->assertSee('Del 1 de agosto de 2026 al 31 de octubre de 2026')
            ->assertSee('10 de noviembre de 2026')->assertDontSee('Fecha de referencia:')
            ->assertSee('Semáforo financiero')->assertSee('Información insuficiente')
            ->assertSee('Planta de ahorro')->assertSee('Registra tu primer aporte')
            ->assertSee('33%')->assertSee('Meta de prueba')->assertSee('Últimos movimientos')
            ->assertSee('Pago')->assertSee('Revisa tu presupuesto');
        $this->assertStringContainsString('no-store', $response->headers->get('Cache-Control'));
        Http::assertSent(fn($r)=>str_ends_with($r->url(),'/dashboard') && $r->hasHeader('Authorization','Bearer access-prueba'));
    }
    public function test_empty_dashboard_does_not_invent_balance(): void
    {
        $d=$this->datos(); foreach(['ingresosAproximados','gastosMensuales','dineroBolsilloEstimado','saldoActual','fechaReferencia'] as $k) $d['perfil'][$k]=null;
        $d['resumenMensual']['contextoActual']['saldoDisponible']=null;
        $d['resumenMensual']['contextoActual']['fechaReferenciaSaldo']=null;
        $d['resumenMensual']['contextoActual']['capacidadAhorro']=['estado'=>'INCOMPLETA','capacidadMensual'=>null];
        $d['planta']['metasActivas']=0;
        $d['perfil']['ahorroReservado']=0; $d['metas']=[]; $d['movimientos']=[];
        $d['planta']['estadoPlanta']='sin_metas'; $d['planta']['mensaje']='Crea una meta';
        $this->fakeDashboard($d);
        $this->withSession($this->sesion())->get('/dashboard')->assertOk()->assertSee('Sin saldo inicial disponible registrado')->assertSee('Crea una meta')->assertSee('indeterminado')
            ->assertSee('href="'.route('perfil.edit').'"', false)
            ->assertDontSee('Dinero de bolsillo')->assertDontSee('Saldo disponible no calculable');
    }
    public function test_dashboard_configured_zero_is_a_valid_balance(): void
    {
        $d = $this->datos();
        $d['resumenMensual']['contextoActual']['saldoDisponible'] = 0;
        $this->fakeDashboard($d);
        $this->withSession($this->sesion())->get('/dashboard')->assertOk()
            ->assertSee('Saldo disponible')->assertSee('$0,00')->assertDontSee('Fecha de referencia:')
            ->assertDontSee('Sin saldo inicial disponible registrado')->assertDontSee('Saldo disponible no calculable');
    }
    public function test_dashboard_preserves_negative_balance_warning(): void
    {
        $d = $this->datos();
        $d['resumenMensual']['contextoActual']['saldoDisponible'] = -125000.50;
        $this->fakeDashboard($d);
        $this->withSession($this->sesion())->get('/dashboard')->assertOk()
            ->assertSee('-125.000,50')->assertSee('Tu saldo disponible es negativo.')
            ->assertDontSee('Dinero de bolsillo');
    }
    public function test_dashboard_does_not_invent_balance_when_reference_exists(): void
    {
        $d = $this->datos();
        $d['resumenMensual']['contextoActual']['saldoDisponible'] = null;
        $this->fakeDashboard($d);
        $this->withSession($this->sesion())->get('/dashboard')->assertOk()
            ->assertSee('Saldo disponible no calculable con la información actual.')
            ->assertSee('href="'.route('perfil.saldo.edit').'"', false)
            ->assertViewHas('perfil', fn($perfil) => $perfil->saldo_actual === null)->assertDontSee('Sin saldo inicial disponible registrado')
            ->assertDontSee('Dinero de bolsillo');
    }
    public function test_expired_token_refreshes_before_dashboard(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()), '*/api/v1/auth/refresh'=>Http::response(['accessToken'=>'nuevo','tokenType'=>'Bearer','expiresIn'=>900,'refreshToken'=>str_repeat('b',43),'refreshExpiresIn'=>604800]), '*/api/v1/dashboard'=>Http::response($this->datos())]);
        $this->withSession($this->sesion(true))->get('/dashboard')->assertOk()->assertSessionHas('spring_auth.access_token','nuevo');
        Http::assertSent(fn($r)=>str_ends_with($r->url(),'/dashboard') && $r->hasHeader('Authorization','Bearer nuevo'));
        $this->assertSame(30, app('router')->getRoutes()->getByName('dashboard')->locksFor());
    }
    public function test_dashboard_401_invalidates_session(): void
    {
        $this->fakeDashboard([],401);
        $this->withSession($this->sesion())->get('/dashboard')->assertRedirect(route('login'))->assertSessionMissing('spring_auth.access_token');
    }
    public function test_dashboard_rejects_invalid_contract(): void
    {
        $d=$this->datos(); unset($d['resumenMensual']['contextoActual']['saldoDisponible']); $this->fakeDashboard($d);
        $this->withSession($this->sesion())->get('/dashboard')->assertStatus(502)->assertSee('no es válida');
    }
    public function test_dashboard_handles_api_error(): void
    {
        $this->fakeDashboard([],500);
        $this->withSession($this->sesion())->get('/dashboard')->assertStatus(502)->assertSee('No fue posible obtener');
    }
    public function test_dashboard_handles_connection_failure(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response($this->identidadFinanciera()), '*/api/v1/dashboard'=>Http::failedConnection()]);
        $this->withSession($this->sesion())->get('/dashboard')->assertStatus(503)->assertSee('no está disponible');
    }
    public function test_reportes_requiere_autenticacion(): void
    {
        $this->get('/reportes')->assertRedirect(route('login'));
        Http::assertNothingSent();
    }
    public function test_dashboard_presenta_estados_de_planta_y_enlaces_sin_registrar_aportes(): void
    {
        foreach (['sin_metas'=>'Sin metas activas', 'sin_aportes'=>'Sin aportes nuevos',
            'floreciendo'=>'Floreciendo', 'marchitandose'=>'Marchitándose', 'necesita_agua'=>'Necesita agua'] as $estado => $etiqueta) {
            $d = $this->datos();
            $d['planta']['estadoPlanta'] = $estado;
            if ($estado === 'sin_metas') { $d['metas'] = []; $d['planta']['metasActivas'] = 0; }
            if (in_array($estado, ['floreciendo','marchitandose','necesita_agua'], true)) {
                $d['planta']['ultimoAporteValido'] = '2026-11-27T10:00:00';
            }
            if (in_array($estado, ['floreciendo','marchitandose'], true)) {
                $d['planta']['ultimoAporteValido'] = $estado === 'floreciendo' ? '2026-11-29T10:00:00' : '2026-11-28T10:00:00';
                $d['planta']['proximoCambioEn'] = '2026-12-01T10:00:00';
                $d['planta']['milisegundosHastaProximoCambio'] = 79200000;
            }
            $this->fakeDashboard($d);
            $response = $this->withSession($this->sesion())->get('/dashboard')->assertOk()
                ->assertSee('data-estado-planta="'.$estado.'"', false)->assertSee($etiqueta)
                ->assertSee('El ahorro inicial no reinicia el contador.')
                ->assertSee('data-theme-toggle', false)->assertDontSee('Cuidar planta (en migración)');
            if ($estado === 'sin_metas') {
                $response->assertSee('href="'.route('metas.create').'"', false)->assertDontSee('Cuidar planta');
            } else {
                $response->assertSee('Cuidar planta')->assertSee('No registra aportes automáticamente.');
            }
            Http::assertNotSent(fn($r) => $r->method() !== 'GET');
        }
    }

    public function test_dashboard_conserva_semaforo_recomendacion_y_hora_de_presentacion(): void
    {
        foreach (['verde','amarillo','rojo','indeterminado'] as $color) {
            $d = $this->datos();
            $d['semaforo']['color'] = $color;
            if ($color !== 'indeterminado') {
                $d['semaforo']['mesesConGastos'] = 3;
                $d['semaforo']['mesesReferencia'][2]['gastos'] = 100000;
                $d['semaforo']['gastoTotalReferencia'] = 300000;
                $d['semaforo']['gastoMensualPromedio'] = 100000;
                $d['semaforo']['mesesCubiertos'] = ['verde'=>3.1,'amarillo'=>2.9999,'rojo'=>0.9999][$color];
                $d['semaforo']['reserva'] = $d['perfil']['ahorroReservado'] = ['verde'=>310000,'amarillo'=>299990,'rojo'=>99990][$color];
                $d['semaforo']['mensaje'] = match ($color) {
                    'verde' => 'Tu ahorro reservado cubre al menos tres meses de gastos.',
                    'amarillo' => 'Tu ahorro reservado cubre entre uno y menos de tres meses de gastos.',
                    'rojo' => 'Tu ahorro reservado cubre menos de un mes de gastos.',
                };
            }
            $d['movimientos'][0]['hora'] = '09:30:21.123456';
            $this->fakeDashboard($d);
            $this->withSession($this->sesion())->get('/dashboard')->assertOk()
                ->assertSee('Estado: '.$color)->assertSee('semaforo-punto semaforo-'.$color, false)
                ->assertSee('¿Cómo se calcula el semáforo?')->assertSee('Revisa tu presupuesto')
                ->assertSee('href="'.route('analisis.index').'"', false)
                ->assertSee('aria-label="Últimos movimientos"', false)
                ->assertSee('09:30')->assertDontSee('09:30:21.123456');
        }
    }
    public function test_dashboard_muestra_contrato_tipado_y_no_texto_anterior(): void
    {
        $d = $this->datos();
        $d['analisis']['ingresos_mes'] = 999999;
        $d['planta']['estadoPlanta'] = 'floreciendo';
        $d['planta']['ultimoAporteValido'] = '2026-11-29T10:00:00';
        $d['planta']['proximoCambioEn'] = '2026-12-01T10:00:00';
        $d['planta']['milisegundosHastaProximoCambio'] = 79200000;
        $this->fakeDashboard($d);
        $this->withSession($this->sesion())->get('/dashboard')->assertOk()
            ->assertSee('Capacidad mensual estimada de ahorro')->assertSee('700.000,00')
            ->assertSee('Meses de cobertura')->assertSee('No determinado')
            ->assertSee('data-planta-espera-ms="79200000"', false)
            ->assertSee('dashboard-refresh.js')->assertSee('Indicadores de respaldo')
            ->assertSee('Prioridad Informativa')->assertSee('Resultados basados en registros.')
            ->assertDontSee('Texto anterior que no debe mostrarse')->assertDontSee('999.999,00');
    }
    public function test_dashboard_rechaza_resumen_de_otro_usuario_y_contrato_incompleto(): void
    {
        $d = $this->datos(); $d['resumenMensual']['usuarioId'] = 456;
        $this->fakeDashboard($d);
        $this->withSession($this->sesion())->get('/dashboard')->assertStatus(502);
        $d = $this->datos(); unset($d['planta']['milisegundosHastaProximoCambio']);
        $this->fakeDashboard($d);
        $this->withSession($this->sesion())->get('/dashboard')->assertStatus(502);
    }
    public function test_dashboard_agrupa_advertencias_y_conserva_detalles_de_recomendaciones(): void
    {
        $d = $this->datos();
        $d['resumenMensual']['estadoDatos'] = 'SOLO_INGRESOS';
        $d['resumenMensual']['cantidadGastos'] = 0;
        $d['resumenMensual']['gastos'] = 0;
        $d['resumenMensual']['balance'] = 300000;
        $d['recomendaciones']['advertencias'] = ['Primera limitación.', 'Segunda limitación.'];
        $this->fakeDashboard($d);
        $this->withSession($this->sesion())->get('/dashboard')->assertOk()
            ->assertSee('dashboard-metas-lista', false)
            ->assertSee('dashboard-recomendaciones-lista', false)
            ->assertSee('100,00 COP')->assertSee('1.000,00 COP')
            ->assertSee('Información insuficiente:')
            ->assertSee('<details class="ahorro-detalle dashboard-contexto-detalle">', false)
            ->assertSee('Contexto y limitaciones del análisis (2)')
            ->assertSee('Primera limitación.')->assertSee('Segunda limitación.')
            ->assertSee('¿Por qué esta recomendación?')->assertSee('Indicadores de respaldo')
            ->assertDontSee('dashboard-metas-grid', false);
    }

    public function test_dashboard_refina_indicadores_y_concordancia_sin_cambiar_datos(): void
    {
        $d = $this->datos();
        $d['nombreUsuario'] = 'ana maría';
        $this->fakeDashboard($d);
        $this->withSession($this->sesion())->get('/dashboard')->assertOk()
            ->assertSee('Hola, Ana María')
            ->assertSee('<h3>Ana María</h3>', false)
            ->assertSee('dashboard-indicadores dashboard-indicadores-principales', false)
            ->assertSeeTextInOrder(['Saldo disponible', 'Ahorro reservado en metas', 'Capacidad mensual estimada de ahorro', 'Resumen financiero del mes'])
            ->assertSee('1 ingreso y 1 gasto.')
            ->assertSee('No equivale al saldo disponible.')
            ->assertSee('aria-label="Actualizar dashboard"', false)
            ->assertViewHas('nombreUsuario', 'ana maría');
        Http::assertNotSent(fn($r) => $r->method() !== 'GET');
    }

    public function test_dashboard_conserva_capacidad_desconocida_cero_y_negativa(): void
    {
        foreach ([['INCOMPLETA', null, 'Desconocida (perfil incompleto)'], ['CERO', 0, 'Igual a cero'], ['NEGATIVA', -25000, '-25.000,00']] as [$estado, $monto, $texto]) {
            $d = $this->datos();
            $d['resumenMensual']['contextoActual']['capacidadAhorro'] = ['estado' => $estado, 'capacidadMensual' => $monto];
            $this->fakeDashboard($d);
            $this->withSession($this->sesion())->get('/dashboard')->assertOk()
                ->assertSee('Capacidad mensual estimada de ahorro')->assertSee($texto)
                ->assertViewHas('capacidad', fn($c) => $c['estado'] === $estado && ($monto === null ? $c['monto'] === null : (float) $c['monto'] === (float) $monto));
        }
    }


    public function test_rbac_dashboard_parcial_conserva_indicadores_sin_enlaces_ajenos(): void
    {
        Http::fake(['*/api/v1/auth/me'=>Http::response(array_replace($this->identidadFinanciera(), ['roles'=>[['codigo'=>'PERSONALIZADO','nombre'=>'Personalizado']], 'permisos'=>['FIN_DASHBOARD']])),
            '*/api/v1/dashboard'=>Http::response($this->datos())]);
        $r = $this->withSession($this->sesion())->get('/dashboard')->assertOk()
            ->assertSee('Semáforo financiero')->assertSee('Planta de ahorro')->assertSee('Revisa tu presupuesto')
            ->assertSee('550.000,00')->assertSee('Meta de prueba')->assertSee('Pago');
        foreach (['perfil.edit','perfil.saldo.edit','metas.index','metas.create','analisis.index','historial.index','notificaciones.index'] as $ruta) {
            $r->assertDontSee('href="'.route($ruta).'"',false);
        }
        Http::assertSentCount(2);
    }
}
