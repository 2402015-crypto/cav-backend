package mx.hotel.backend_cav.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;

import mx.hotel.backend_cav.dto.EntradaManualRequest;
import mx.hotel.backend_cav.dto.NombreRequest;
import mx.hotel.backend_cav.entity.ColorVehiculo;
import mx.hotel.backend_cav.entity.Conductor;
import mx.hotel.backend_cav.entity.Empresa;
import mx.hotel.backend_cav.entity.EstatusVisita;
import mx.hotel.backend_cav.entity.MarcaVehiculo;
import mx.hotel.backend_cav.entity.RegistroAcceso;
import mx.hotel.backend_cav.entity.TipoVisitante;
import mx.hotel.backend_cav.entity.Usuario;
import mx.hotel.backend_cav.entity.Vehiculo;
import mx.hotel.backend_cav.entity.Transportadora;
import mx.hotel.backend_cav.repository.ColorVehiculoRepository;
import mx.hotel.backend_cav.repository.ConductorRepository;
import mx.hotel.backend_cav.repository.DatosVisitanteRepository;
import mx.hotel.backend_cav.repository.EmpresaRepository;
import mx.hotel.backend_cav.repository.EstatusVisitaRepository;
import mx.hotel.backend_cav.repository.MarcaVehiculoRepository;
import mx.hotel.backend_cav.repository.OcrHistorialRepository;
import mx.hotel.backend_cav.repository.RegistroAccesoRepository;
import mx.hotel.backend_cav.repository.TipoVisitanteRepository;
import mx.hotel.backend_cav.repository.TransportadoraRepository;
import mx.hotel.backend_cav.repository.UsuarioRepository;
import mx.hotel.backend_cav.repository.VehiculoRepository;

class CatalogosAuditoriaTest {

    @Test
    void registraProveedorNuevoDesdeFormularioOperativoEnBitacora() {
        registrarEntradaConCatalogoNuevo("proveedores", "Acme", null,
                "Agregó proveedor \"Acme\"");
    }

    @Test
    void registraTransportadoraNuevaDesdeFormularioOperativoEnBitacora() {
        registrarEntradaConCatalogoNuevo("transportadoras", null, "Van X",
                "Agregó transportadora \"Van X\"");
    }

    private void registrarEntradaConCatalogoNuevo(String tipoRegistro, String empresaNombre,
            String transportadoraNombre, String descripcionEsperada) {
        VehiculoRepository vehiculoRepository = mock(VehiculoRepository.class);
        MarcaVehiculoRepository marcaRepository = mock(MarcaVehiculoRepository.class);
        ColorVehiculoRepository colorRepository = mock(ColorVehiculoRepository.class);
        ConductorRepository conductorRepository = mock(ConductorRepository.class);
        RegistroAccesoRepository registroRepository = mock(RegistroAccesoRepository.class);
        DatosVisitanteRepository datosRepository = mock(DatosVisitanteRepository.class);
        TipoVisitanteRepository tipoRepository = mock(TipoVisitanteRepository.class);
        EstatusVisitaRepository estatusRepository = mock(EstatusVisitaRepository.class);
        UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);
        EmpresaRepository empresaRepository = mock(EmpresaRepository.class);
        TransportadoraRepository transportadoraRepository = mock(TransportadoraRepository.class);
        OcrHistorialRepository ocrRepository = mock(OcrHistorialRepository.class);
        OcrHistorialService ocrHistorialService = mock(OcrHistorialService.class);
        AuditoriaService auditoriaService = mock(AuditoriaService.class);

        UserDetails userDetails = mock(UserDetails.class);
        when(userDetails.getUsername()).thenReturn("operador");
        when(registroRepository.findTopByPlacaRegistradaIgnoreCaseAndFechaSalidaIsNullOrderByFechaEntradaDesc("ABC123"))
                .thenReturn(Optional.empty());
        when(marcaRepository.findByNombreIgnoreCase("N/A")).thenReturn(Optional.empty());
        when(marcaRepository.save(any(MarcaVehiculo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(colorRepository.findByNombreIgnoreCase("N/A")).thenReturn(Optional.empty());
        when(colorRepository.save(any(ColorVehiculo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(vehiculoRepository.findByPlacaIgnoreCase("ABC123")).thenReturn(Optional.empty());
        when(vehiculoRepository.save(any(Vehiculo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(usuarioRepository.findByUsuarioIgnoreCase("operador")).thenReturn(Optional.of(new Usuario()));
        when(conductorRepository.findFirstByNombreIgnoreCase("Conductor de prueba"))
                .thenReturn(Optional.empty());
        when(conductorRepository.save(any(Conductor.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        String tipoVisitante = "proveedores".equals(tipoRegistro) ? "Proveedores" : "Transportadoras";
        when(tipoRepository.findByNombreIgnoreCase(tipoVisitante)).thenReturn(Optional.of(new TipoVisitante()));
        when(estatusRepository.findByNombreIgnoreCase("ACTIVO")).thenReturn(Optional.of(new EstatusVisita()));
        when(registroRepository.save(any(RegistroAcceso.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        if (empresaNombre != null) {
            when(empresaRepository.findByNombreIgnoreCase(empresaNombre)).thenReturn(Optional.empty());
            when(empresaRepository.save(any(Empresa.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));
        }
        if (transportadoraNombre != null) {
            when(transportadoraRepository.findByNombreIgnoreCase(transportadoraNombre)).thenReturn(Optional.empty());
            when(transportadoraRepository.save(any(Transportadora.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));
        }

        EntradaManualService service = new EntradaManualService(
                vehiculoRepository,
                marcaRepository,
                colorRepository,
                conductorRepository,
                registroRepository,
                datosRepository,
                tipoRepository,
                estatusRepository,
                usuarioRepository,
                empresaRepository,
                new ApplicationTimeService("UTC"),
                transportadoraRepository,
                ocrRepository,
                ocrHistorialService,
                auditoriaService);
        EntradaManualRequest request = new EntradaManualRequest(
                tipoRegistro,
                "Conductor de prueba",
                null,
                empresaNombre,
                transportadoraNombre,
                null,
                null,
                "ABC123",
                null,
                "transportadoras".equals(tipoRegistro) ? "IN" : null,
                null,
                null,
                null,
                null,
                LocalDateTime.of(2026, 1, 1, 12, 0),
                null,
                "Manual");

        service.registrar(request, userDetails);

        verify(auditoriaService).registrar(userDetails, "GESTION_CATALOGOS",
                descripcionEsperada, null, null);
    }

    @Test
    void registraCambiosAdministrativosDeProveedorEnBitacora() {
        EmpresaRepository repository = mock(EmpresaRepository.class);
        RegistroAccesoRepository registroRepository = mock(RegistroAccesoRepository.class);
        AuditoriaService auditoriaService = mock(AuditoriaService.class);
        UserDetails userDetails = mock(UserDetails.class);
        EmpresaService service = new EmpresaService(repository, registroRepository, auditoriaService);

        when(repository.existsByNombreIgnoreCase("Acme")).thenReturn(false);
        when(repository.save(any(Empresa.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Empresa existente = new Empresa();
        existente.setNombre("Acme");
        when(repository.findById(7)).thenReturn(Optional.of(existente));
        when(repository.existsByNombreIgnoreCaseAndIdNot("Acme norte", 7)).thenReturn(false);

        service.crear(new NombreRequest("acme"), userDetails);
        service.actualizar(7, new NombreRequest("acme norte"), userDetails);
        service.eliminar(7, userDetails);

        verify(auditoriaService).registrar(userDetails, "GESTION_CATALOGOS",
                "Agregó proveedor \"Acme\"", null, null);
        verify(auditoriaService).registrar(userDetails, "GESTION_CATALOGOS",
                "Modificó proveedor \"Acme norte\"", null, null);
        verify(auditoriaService).registrar(userDetails, "GESTION_CATALOGOS",
                "Eliminó proveedor \"Acme norte\"", null, null);
    }

    @Test
    void registraCambiosAdministrativosDeTransportadoraEnBitacora() {
        TransportadoraRepository repository = mock(TransportadoraRepository.class);
        RegistroAccesoRepository registroRepository = mock(RegistroAccesoRepository.class);
        AuditoriaService auditoriaService = mock(AuditoriaService.class);
        UserDetails userDetails = mock(UserDetails.class);
        TransportadoraService service = new TransportadoraService(repository, registroRepository, auditoriaService);

        when(repository.existsByNombreIgnoreCase("Van X")).thenReturn(false);
        when(repository.save(any(Transportadora.class))).thenAnswer(invocation -> invocation.getArgument(0));
        Transportadora existente = new Transportadora();
        existente.setNombre("Van X");
        when(repository.findById(7)).thenReturn(Optional.of(existente));
        when(repository.existsByNombreIgnoreCaseAndIdNot("Van x Norte", 7)).thenReturn(false);

        service.crear(new NombreRequest("van x"), userDetails);
        service.actualizar(7, new NombreRequest("van x Norte"), userDetails);
        service.eliminar(7, userDetails);

        verify(auditoriaService).registrar(userDetails, "GESTION_CATALOGOS",
                "Agregó transportadora \"Van x\"", null, null);
        verify(auditoriaService).registrar(userDetails, "GESTION_CATALOGOS",
                "Modificó transportadora \"Van x Norte\"", null, null);
        verify(auditoriaService).registrar(userDetails, "GESTION_CATALOGOS",
                "Eliminó transportadora \"Van x Norte\"", null, null);
    }
}
