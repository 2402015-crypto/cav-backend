package mx.hotel.backend_cav.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.core.userdetails.UserDetails;

import mx.hotel.backend_cav.dto.SalidaRequest;
import mx.hotel.backend_cav.entity.RegistroAcceso;
import mx.hotel.backend_cav.repository.DatosVisitanteRepository;
import mx.hotel.backend_cav.repository.OcrHistorialRepository;
import mx.hotel.backend_cav.repository.RegistroAccesoRepository;

class SalidaServiceTest {

    @Test
    void convertsAutomaticExitInstantToConfiguredTimezoneBeforeSaving() {
        RegistroAccesoRepository registroRepository = mock(RegistroAccesoRepository.class);
        DatosVisitanteRepository datosRepository = mock(DatosVisitanteRepository.class);
        OcrHistorialRepository ocrRepository = mock(OcrHistorialRepository.class);
        AuditoriaService auditoriaService = mock(AuditoriaService.class);
        RegistroAcceso registro = new RegistroAcceso();
        registro.setFechaEntrada(LocalDateTime.of(2026, 11, 28, 12, 0));
        registro.setPlacaRegistrada("ABC123");
        registro.setObservaciones("Autorizado por recepción");
        when(registroRepository.findById(1)).thenReturn(Optional.of(registro));
        when(registroRepository.save(any(RegistroAcceso.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        SalidaService service = new SalidaService(registroRepository,
                new ApplicationTimeService("America/Cancun"), datosRepository, ocrRepository, auditoriaService);
        SalidaRequest request = new SalidaRequest("", Instant.parse("2026-11-28T18:15:00Z"), null);

        service.registrar(1, request, mock(UserDetails.class));

        ArgumentCaptor<RegistroAcceso> registroCaptor = ArgumentCaptor.forClass(RegistroAcceso.class);
        verify(registroRepository).save(registroCaptor.capture());
        assertEquals(LocalDateTime.of(2026, 11, 28, 13, 15), registroCaptor.getValue().getFechaSalida());
        assertEquals("Autorizado por recepción", registroCaptor.getValue().getObservaciones());
    }
}
