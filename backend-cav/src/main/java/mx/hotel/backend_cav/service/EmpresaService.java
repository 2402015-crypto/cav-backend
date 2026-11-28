package mx.hotel.backend_cav.service;

import org.springframework.stereotype.Service;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.transaction.annotation.Transactional;

import mx.hotel.backend_cav.dto.NombreRequest;
import mx.hotel.backend_cav.dto.NombreResponse;
import mx.hotel.backend_cav.entity.Empresa;
import mx.hotel.backend_cav.repository.EmpresaRepository;
import mx.hotel.backend_cav.repository.RegistroAccesoRepository;

@Service
public class EmpresaService extends AbstractNombreService<Empresa> {

    private final RegistroAccesoRepository registroRepository;
    private final AuditoriaService auditoriaService;

    public EmpresaService(EmpresaRepository repository, RegistroAccesoRepository registroRepository,
            AuditoriaService auditoriaService) {
        super(repository, Empresa::new, "Empresa");
        this.registroRepository = registroRepository;
        this.auditoriaService = auditoriaService;
    }

    @Override
    @Transactional
    public NombreResponse crear(NombreRequest request, UserDetails userDetails) {
        NombreResponse creada = super.crear(request);
        auditoriaService.registrar(userDetails, "GESTION_CATALOGOS",
                "Agregó proveedor \"" + creada.nombre() + "\"", null, null);
        return creada;
    }

    @Override
    @Transactional
    public NombreResponse actualizar(Integer id, NombreRequest request, UserDetails userDetails) {
        NombreResponse actualizada = super.actualizar(id, request);
        auditoriaService.registrar(userDetails, "GESTION_CATALOGOS",
                "Modificó proveedor \"" + actualizada.nombre() + "\"", null, null);
        return actualizada;
    }

    @Override
    @Transactional
    public void eliminar(Integer id) {
        registroRepository.desvincularEmpresa(id);
        super.eliminar(id);
    }

    @Override
    @Transactional
    public void eliminar(Integer id, UserDetails userDetails) {
        String nombre = super.obtener(id).nombre();
        eliminar(id);
        auditoriaService.registrar(userDetails, "GESTION_CATALOGOS",
                "Eliminó proveedor \"" + nombre + "\"", null, null);
    }
}