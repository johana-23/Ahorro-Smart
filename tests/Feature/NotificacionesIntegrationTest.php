<?php

namespace Tests\Feature;

use Illuminate\Support\Facades\Http;
use Tests\TestCase;

class NotificacionesIntegrationTest extends TestCase
{
    protected function setUp(): void
    {
        parent::setUp();
        config(['services.smart_ahorro_api.url'=>'http://127.0.0.1:8080','session.block_store'=>'array']);
        Http::preventStrayRequests();
    }
    private function sesion(): array
    {
        return ['spring_auth'=>['user_id'=>123,'access_token'=>'access-prueba','refresh_token'=>str_repeat('a',43),'expires_at'=>time()+500,'refresh_expires_at'=>time()+3600]];
    }
    private function aviso(array $cambios = []): array
    {
        return array_replace(['usuarioId'=>123,'id'=>7,'mensaje'=>'Aviso de ahorro','tipoNotificacion'=>'recordatorio','fechaEnvio'=>'2026-12-06T09:00:00','estado'=>'no_leida'],$cambios);
    }
    private function preferencia(array $cambios = []): array
    {
        return array_replace(['usuarioId'=>123,'configurada'=>false,'habilitado'=>false,'frecuencia'=>'semanal','horaPreferida'=>'09:00','fechaUltimaGeneracion'=>null],$cambios);
    }
    private function pagina(array $aviso): array
    {
        return ['usuarioId'=>123,'contenido'=>[$aviso],'pagina'=>0,'tamano'=>15,'totalElementos'=>1,'totalPaginas'=>1];
    }
    private function preparar(array $aviso, array $preferencia): void
    {
        Http::fake(function ($r) use ($aviso,$preferencia) {
            return match (parse_url($r->url(), PHP_URL_PATH)) {
                '/api/v1/auth/me'=>Http::response($this->identidadFinanciera()),
                '/api/v1/perfil'=>Http::response(['usuarioId'=>123,'nombreUsuario'=>'Johana']),
                '/api/v1/notificaciones'=>Http::response($this->pagina($aviso)),
                '/api/v1/notificaciones/no-leidas'=>Http::response(['usuarioId'=>123,'noLeidas'=>1]),
                '/api/v1/notificaciones/preferencias'=>Http::response($preferencia),
                '/api/v1/notificaciones/7/leida'=>Http::response($this->aviso(['estado'=>'leida'])),
                default=>Http::response([],404),
            };
        });
    }
    public function test_bandeja_autenticada_con_filtro_y_nombre(): void
    {
        $this->get('/notificaciones')->assertRedirect(route('login'));
        Http::assertNothingSent();
        $this->preparar($this->aviso(),$this->preferencia());
        $this->withSession($this->sesion())->get('/notificaciones?estado=no_leida')->assertOk()
            ->assertSee('Aviso de ahorro')->assertSee('Johana')->assertSee('1 sin leer')->assertSee('Guardar preferencias')->assertSee('aria-label="Filtros de notificaciones"', false)->assertSee('notificacion-nueva', false)->assertSee('data-theme-toggle', false);
        Http::assertSent(fn($r)=>$r->method()==='GET' && str_contains($r->url(),'/notificaciones?') && str_contains($r->url(),'estado=no_leida') && $r->hasHeader('Authorization','Bearer access-prueba'));
    }
    public function test_marcar_leida_y_guardar_preferencias_sin_enviar_identidad(): void
    {
        $this->preparar($this->aviso(),$this->preferencia(['configurada'=>true,'habilitado'=>true,'frecuencia'=>'mensual','horaPreferida'=>'07:30']));
        $this->withSession($this->sesion())->post('/notificaciones/7/leida')->assertRedirect(route('notificaciones.index'));
        $this->post('/notificaciones/preferencias',['habilitado'=>'1','frecuencia'=>'mensual','horaPreferida'=>'07:30','usuarioId'=>999,'fechaUltimaGeneracion'=>'2026-01-01'])->assertRedirect(route('notificaciones.index'));
        Http::assertSent(fn($r)=>$r->method()==='POST' && str_ends_with($r->url(),'/7/leida') && $r->hasHeader('Authorization','Bearer access-prueba'));
        Http::assertSent(fn($r)=>$r->method()==='PUT' && str_ends_with($r->url(),'/preferencias') && $r->data()===['habilitado'=>true,'frecuencia'=>'mensual','horaPreferida'=>'07:30']);
    }
    public function test_rechaza_datos_invalidos_y_respuestas_de_otro_usuario(): void
    {
        $this->preparar($this->aviso(['usuarioId'=>999]),$this->preferencia());
        $this->withSession($this->sesion())->from('/notificaciones')->post('/notificaciones/preferencias',['habilitado'=>'1','frecuencia'=>'mensual','horaPreferida'=>'25:00'])->assertSessionHasErrors('horaPreferida');
        Http::assertNotSent(fn($r)=>$r->method()==='PUT');
        $this->get('/notificaciones')->assertStatus(502)->assertDontSee('Aviso de ahorro');
    }
}
