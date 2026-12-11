package com.smartahorro.smart_ahorro_api.service;

import com.smartahorro.smart_ahorro_api.dto.AdminEstadisticasResponse;
import com.smartahorro.smart_ahorro_api.repository.RolRepository;
import com.smartahorro.smart_ahorro_api.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminEstadisticasServiceTests {
    private final UserRepository usuarios = mock(UserRepository.class);
    private final RolRepository roles = mock(RolRepository.class);
    private final AdminEstadisticasService servicio = new AdminEstadisticasService(usuarios, roles);

    private void preparar(long ut, long ua, long rt, long ra) {
        when(usuarios.count()).thenReturn(ut);
        when(usuarios.countByActivoTrue()).thenReturn(ua);
        when(roles.count()).thenReturn(rt);
        when(roles.countByActivoTrue()).thenReturn(ra);
    }

    @Test void resumeCuentasYRolesSinConsultarEntidades() {
        preparar(12L, 9L, 5L, 3L);
        assertEquals(new AdminEstadisticasResponse(12, 9, 3, 5, 3, 2), servicio.consultar());
        verify(usuarios).count();
        verify(usuarios).countByActivoTrue();
        verify(roles).count();
        verify(roles).countByActivoTrue();
        verifyNoMoreInteractions(usuarios, roles);
    }

    @Test void instalacionSinUsuariosConRolesBase() {
        preparar(0, 0, 2, 2);
        assertEquals(new AdminEstadisticasResponse(0, 0, 0, 2, 2, 0), servicio.consultar());
    }

    @Test void todosUsuariosActivosYRolesPersonalizadosInactivos() {
        preparar(7, 7, 4, 2);
        assertEquals(new AdminEstadisticasResponse(7, 7, 0, 4, 2, 2), servicio.consultar());
    }

    @Test void falloPersistenciaNoDevuelveConteosFalsos() {
        when(usuarios.count()).thenThrow(new DataAccessResourceFailureException("BD no disponible"));
        assertThrows(DataAccessResourceFailureException.class, servicio::consultar);
        verifyNoInteractions(roles);
    }
}
