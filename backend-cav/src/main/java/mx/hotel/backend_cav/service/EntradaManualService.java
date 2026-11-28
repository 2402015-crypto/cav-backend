package mx.hotel.backend_cav.service;

import java.util.List;
import java.util.Locale;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import mx.hotel.backend_cav.dto.EntradaLookupResponse;
import mx.hotel.backend_cav.dto.EntradaManualRequest;
import mx.hotel.backend_cav.dto.EntradaManualResponse;
import mx.hotel.backend_cav.entity.ColorVehiculo;
import mx.hotel.backend_cav.entity.Conductor;
import mx.hotel.backend_cav.entity.DatosVisitante;
import mx.hotel.backend_cav.entity.EstatusVisita;
import mx.hotel.backend_cav.entity.Empresa;
import mx.hotel.backend_cav.entity.MarcaVehiculo;
import mx.hotel.backend_cav.entity.MetodoRegistro;
import mx.hotel.backend_cav.entity.RegistroAcceso;
import mx.hotel.backend_cav.entity.TipoVisitante;
import mx.hotel.backend_cav.entity.TipoMovimiento;
import mx.hotel.backend_cav.entity.Usuario;
import mx.hotel.backend_cav.entity.Vehiculo;
import mx.hotel.backend_cav.entity.Transportadora;
import mx.hotel.backend_cav.exception.BadRequestException;
import mx.hotel.backend_cav.exception.ConflictException;
import mx.hotel.backend_cav.exception.ResourceNotFoundException;
import mx.hotel.backend_cav.repository.ColorVehiculoRepository;
import mx.hotel.backend_cav.repository.ConductorRepository;
import mx.hotel.backend_cav.repository.DatosVisitanteRepository;
import mx.hotel.backend_cav.repository.EstatusVisitaRepository;
import mx.hotel.backend_cav.repository.EmpresaRepository;
import mx.hotel.backend_cav.repository.MarcaVehiculoRepository;
import mx.hotel.backend_cav.repository.OcrHistorialRepository;
import mx.hotel.backend_cav.repository.RegistroAccesoRepository;
import mx.hotel.backend_cav.repository.TipoVisitanteRepository;
import mx.hotel.backend_cav.repository.TransportadoraRepository;
import mx.hotel.backend_cav.repository.UsuarioRepository;
import mx.hotel.backend_cav.repository.VehiculoRepository;

@Service
public class EntradaManualService {

    private final VehiculoRepository vehiculoRepository;
    private final MarcaVehiculoRepository marcaRepository;
    private final ColorVehiculoRepository colorRepository;
    private final ConductorRepository conductorRepository;
    private final RegistroAccesoRepository registroRepository;
    private final DatosVisitanteRepository datosRepository;
    private final TipoVisitanteRepository tipoRepository;
    private final EstatusVisitaRepository estatusRepository;
    private final UsuarioRepository usuarioRepository;
    private final EmpresaRepository empresaRepository;
    private final ApplicationTimeService timeService;
    private final TransportadoraRepository transportadoraRepository;
    private final OcrHistorialRepository ocrRepository;
    private final OcrHistorialService ocrHistorialService;
    private final AuditoriaService auditoriaService;

    public EntradaManualService(
            VehiculoRepository vehiculoRepository,
            MarcaVehiculoRepository marcaRepository,
            ColorVehiculoRepository colorRepository,
            ConductorRepository conductorRepository,
            RegistroAccesoRepository registroRepository,
            DatosVisitanteRepository datosRepository,
            TipoVisitanteRepository tipoRepository,
            EstatusVisitaRepository estatusRepository,
            UsuarioRepository usuarioRepository,
            EmpresaRepository empresaRepository,
            ApplicationTimeService timeService,
            TransportadoraRepository transportadoraRepository,
            OcrHistorialRepository ocrRepository,
            OcrHistorialService ocrHistorialService,
            AuditoriaService auditoriaService) {
        this.vehiculoRepository = vehiculoRepository;
        this.marcaRepository = marcaRepository;
        this.colorRepository = colorRepository;
        this.conductorRepository = conductorRepository;
        this.registroRepository = registroRepository;
        this.datosRepository = datosRepository;
        this.tipoRepository = tipoRepository;
        this.estatusRepository = estatusRepository;
        this.usuarioRepository = usuarioRepository;
        this.empresaRepository = empresaRepository;
        this.timeService = timeService;
        this.transportadoraRepository = transportadoraRepository;
        this.ocrRepository = ocrRepository;
        this.ocrHistorialService = ocrHistorialService;
        this.auditoriaService = auditoriaService;
    }

    @Transactional(readOnly = true)
    public EntradaLookupResponse buscar(String placa) {
        String placaNormalizada = normalizar(placa, "La placa es obligatoria");
        return vehiculoRepository.findByPlacaIgnoreCase(placaNormalizada)
                .map(vehiculo -> datosPrevios(vehiculo, placaNormalizada))
                .orElseGet(() -> new EntradaLookupResponse(false, placaNormalizada, null, null, null, null, null, null, null, null, null, null, null, null));
    }

    @Transactional
    public EntradaManualResponse registrar(EntradaManualRequest request, UserDetails userDetails) {
        String placa = normalizar(request.placa(), "La placa es obligatoria").toUpperCase(Locale.ROOT);
        registroRepository.findTopByPlacaRegistradaIgnoreCaseAndFechaSalidaIsNullOrderByFechaEntradaDesc(placa)
                .ifPresent(registro -> {
                    throw new ConflictException("El vehículo ya tiene un registro previo activo");
                });
        boolean proveedor = "proveedores".equalsIgnoreCase(request.tipoRegistro());
        boolean transportadoraRegistro = "transportadoras".equalsIgnoreCase(request.tipoRegistro());
        boolean taxi = "taxis".equalsIgnoreCase(request.tipoRegistro());
        MarcaVehiculo marca = obtenerMarca(request.marca(), !proveedor && !transportadoraRegistro && !taxi);
        ColorVehiculo color = obtenerColor(request.color(), !proveedor && !transportadoraRegistro && !taxi);
        Empresa empresa = proveedor ? obtenerEmpresa(request.empresa(), userDetails) : null;
        Transportadora transportadora = transportadoraRegistro
                ? obtenerTransportadora(request.transportadora(), userDetails) : null;
        Vehiculo vehiculo = vehiculoRepository.findByPlacaIgnoreCase(placa).orElseGet(Vehiculo::new);
        vehiculo.setPlaca(placa);
        vehiculo.setMarca(marca);
        vehiculo.setColor(color);
        vehiculo.setActivo(true);
        vehiculo = vehiculoRepository.save(vehiculo);

        Usuario usuario = usuarioRepository.findByUsuarioIgnoreCase(userDetails.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Usuario autenticado no encontrado"));
        Conductor conductor = conductorRepository.findFirstByNombreIgnoreCase(request.nombreCompleto().trim())
                .orElseGet(Conductor::new);
        conductor.setNombre(request.nombreCompleto().trim());
        conductor = conductorRepository.save(conductor);

        RegistroAcceso registro = new RegistroAcceso();
        registro.setUsuario(usuario);
        registro.setVehiculo(vehiculo);
        registro.setConductor(conductor);
        registro.setEmpresa(empresa);
        registro.setTransportadora(transportadora);
        registro.setTipoVisitante(resolverTipo(request.tipoRegistro()));
        registro.setEstatus(resolverEstatus());
        registro.setMetodoRegistro(resolverMetodoRegistro(request));
        if (transportadoraRegistro) {
            registro.setTipoMovimiento(resolverMovimiento(request.tipoMovimiento()));
        }
        registro.setPlacaRegistrada(placa);
        registro.setFechaEntrada(request.fechaEntrada() != null ? request.fechaEntrada() : timeService.now());
        registro.setObservaciones(blankToNull(request.observaciones()));
        RegistroAcceso registroGuardado = registroRepository.save(registro);
        if (request.idOcr() != null) {
            ocrRepository.findById(request.idOcr()).ifPresent(ocr -> {
                ocr.vincularRegistro(registroGuardado);
                ocrRepository.save(ocr);
            });
            ocrHistorialService.registrarCorreccion(request.idOcr(), placa, userDetails.getUsername());
        }

        DatosVisitante datos = new DatosVisitante();
        datos.setRegistro(registroGuardado);
        if ("general".equalsIgnoreCase(request.tipoRegistro())) {
            datos.setDepartamento(blankToNull(request.area()));
        } else if (proveedor) {
            datos.setAreaDestino(blankToNull(request.destino()));
        } else if (transportadoraRegistro) {
            datos.setVillaHuesped(blankToNull(request.villa()));
            datos.setNumeroPax(request.numeroPax());
        } else if (taxi) {
            datos.setNumeroUnidad(blankToNull(request.numeroUnidad()));
            datos.setVillaHuesped(blankToNull(request.villa()));
            datos.setDestino(blankToNull(request.destino()));
        } else {
            datos.setAreaDestino(blankToNull(request.area()));
        }
        datosRepository.save(datos);
        auditoriaService.registrar(userDetails, "REGISTRO_ENTRADA",
                "Registró entrada " + placa, registroGuardado.getId(), placa);
        return new EntradaManualResponse(registroGuardado.getId(), placa, registroGuardado.getFechaEntrada());
    }

    private EntradaLookupResponse datosPrevios(Vehiculo vehiculo, String placa) {
        return registroRepository.findTopByPlacaRegistradaIgnoreCaseOrderByFechaEntradaDesc(placa)
                .or(() -> registroRepository.findTopByVehiculoPlacaIgnoreCaseOrderByFechaEntradaDesc(placa))
                .map(registro -> {
                        DatosVisitante datos = datosRepository.findByRegistro_Id(registro.getId()).orElse(null);
                            boolean proveedor = registro.getTipoVisitante() != null
                            && registro.getTipoVisitante().getNombre().toLowerCase(Locale.ROOT).contains("proveedor");
                            boolean transportadora = registro.getTipoVisitante() != null
                                && registro.getTipoVisitante().getNombre().toLowerCase(Locale.ROOT).contains("transportadora");
                        boolean taxi = registro.getTipoVisitante() != null
                                && registro.getTipoVisitante().getNombre().toLowerCase(Locale.ROOT).contains("taxi");
                        String area = datos == null ? null : proveedor ? datos.getAreaDestino()
                            : datos.getDepartamento() != null ? datos.getDepartamento() : datos.getAreaDestino();
                            return new EntradaLookupResponse(true, placa,
                            registro.getConductor() == null ? null : registro.getConductor().getNombre(), area,
                            registro.getEmpresa() == null ? null : registro.getEmpresa().getNombre(),
                                registro.getTransportadora() == null ? null : registro.getTransportadora().getNombre(),
                            valorOpcional(vehiculo.getMarca() == null ? null : vehiculo.getMarca().getNombre()),
                                valorOpcional(vehiculo.getColor() == null ? null : vehiculo.getColor().getNombre()),
                                transportadora && registro.getTipoMovimiento() != null ? registro.getTipoMovimiento().name() : null,
                                transportadora && datos != null ? datos.getVillaHuesped() : null,
                                transportadora && datos != null ? datos.getNumeroPax() : null,
                                taxi && datos != null ? datos.getNumeroUnidad() : null,
                                taxi && datos != null ? datos.getDestino() : null,
                                registro.getFechaEntrada());
                })
                        .orElseGet(() -> new EntradaLookupResponse(true, placa, null, null, null, null,
                        valorOpcional(vehiculo.getMarca() == null ? null : vehiculo.getMarca().getNombre()),
                            valorOpcional(vehiculo.getColor() == null ? null : vehiculo.getColor().getNombre()), null, null, null, null, null, null));
    }

    private String valorOpcional(String valor) {
        return valor == null || valor.isBlank() ? "N/A" : valor;
    }

    private MetodoRegistro resolverMetodoRegistro(EntradaManualRequest request) {
        if (request.metodoRegistro() != null && !request.metodoRegistro().isBlank()) {
            try {
                return MetodoRegistro.valueOf(request.metodoRegistro().trim());
            } catch (IllegalArgumentException exception) {
                throw new BadRequestException("El método de registro no es válido");
            }
        }
        return request.idOcr() == null ? MetodoRegistro.Manual : MetodoRegistro.Automatico;
    }

    private MarcaVehiculo obtenerMarca(String nombre, boolean obligatoria) {
        if (nombre == null || nombre.isBlank()) {
            if (obligatoria) throw new BadRequestException("La marca es obligatoria");
            nombre = "N/A";
        }
        String valor = capitalizarPrimeraLetra(nombre.trim());
        return marcaRepository.findByNombreIgnoreCase(valor).orElseGet(() -> {
            MarcaVehiculo nueva = new MarcaVehiculo();
            nueva.setNombre(valor);
            return marcaRepository.save(nueva);
        });
    }

    private ColorVehiculo obtenerColor(String nombre, boolean obligatoria) {
        if (nombre == null || nombre.isBlank()) {
            if (obligatoria) throw new BadRequestException("El color es obligatorio");
            nombre = "N/A";
        }
        String valor = capitalizarPrimeraLetra(nombre.trim());
        return colorRepository.findByNombreIgnoreCase(valor).orElseGet(() -> {
            ColorVehiculo nuevo = new ColorVehiculo();
            nuevo.setNombre(valor);
            return colorRepository.save(nuevo);
        });
    }

    private Empresa obtenerEmpresa(String nombre, UserDetails userDetails) {
        String valor = capitalizarPrimeraLetra(normalizar(nombre, "La empresa es obligatoria"));
        return empresaRepository.findByNombreIgnoreCase(valor).orElseGet(() -> {
            Empresa nueva = new Empresa();
            nueva.setNombre(valor);
            Empresa guardada = empresaRepository.save(nueva);
            auditoriaService.registrar(userDetails, "GESTION_CATALOGOS",
                    "Agregó proveedor \"" + guardada.getNombre() + "\"", null, null);
            return guardada;
        });
    }

    private Transportadora obtenerTransportadora(String nombre, UserDetails userDetails) {
        String valor = capitalizarPrimeraLetra(normalizar(nombre, "La transportadora es obligatoria"));
        return transportadoraRepository.findByNombreIgnoreCase(valor).orElseGet(() -> {
            Transportadora nueva = new Transportadora();
            nueva.setNombre(valor);
            Transportadora guardada = transportadoraRepository.save(nueva);
            auditoriaService.registrar(userDetails, "GESTION_CATALOGOS",
                    "Agregó transportadora \"" + guardada.getNombre() + "\"", null, null);
            return guardada;
        });
    }

    private TipoMovimiento resolverMovimiento(String movimiento) {
        if (movimiento == null || movimiento.isBlank()) {
            throw new BadRequestException("El tipo de movimiento es obligatorio para transportadoras");
        }
        try {
            return TipoMovimiento.valueOf(movimiento.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("El tipo de movimiento debe ser IN u OUT");
        }
    }

    private TipoVisitante resolverTipo(String tipoRegistro) {
        List<String> nombres = switch (tipoRegistro.trim().toLowerCase(Locale.ROOT)) {
            case "general" -> List.of("Registro general", "Colaboradores", "Colaborador");
            case "proveedores" -> List.of("Proveedores", "Proveedor");
            case "transportadoras" -> List.of("Transportadoras", "Transportadora");
            case "taxis" -> List.of("Taxis", "Taxi");
            default -> throw new BadRequestException("Tipo de registro inválido");
        };
        for (String nombre : nombres) {
            var tipo = tipoRepository.findByNombreIgnoreCase(nombre);
            if (tipo.isPresent()) {
                return tipo.get();
            }
        }
        throw new ResourceNotFoundException("El tipo de visitante no está configurado");
    }

    private EstatusVisita resolverEstatus() {
        return estatusRepository.findByNombreIgnoreCase("ACTIVO")
                .or(() -> estatusRepository.findByNombreIgnoreCase("EN SITIO"))
                .or(() -> estatusRepository.findByNombreIgnoreCase("PENDIENTE"))
                .orElseGet(() -> estatusRepository.findAll().stream().findFirst()
                        .orElseThrow(() -> new ResourceNotFoundException("El estatus de visita no está configurado")));
    }

    private String normalizar(String valor, String mensaje) {
        if (valor == null || valor.isBlank()) throw new BadRequestException(mensaje);
        return valor.trim();
    }

    private String blankToNull(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private String capitalizarPrimeraLetra(String valor) {
        return Character.toUpperCase(valor.charAt(0)) + valor.substring(1);
    }
}