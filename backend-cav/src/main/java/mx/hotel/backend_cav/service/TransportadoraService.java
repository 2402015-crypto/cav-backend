package mx.hotel.backend_cav.service;

import org.springframework.stereotype.Service;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.transaction.annotation.Transactional;

import mx.hotel.backend_cav.dto.NombreRequest;
import mx.hotel.backend_cav.dto.NombreResponse;
import mx.hotel.backend_cav.entity.Transportadora;
import mx.hotel.backend_cav.repository.TransportadoraRepository;
import mx.hotel.backend_cav.repository.RegistroAccesoRepository;

@Service
public class TransportadoraService extends AbstractNombreService<Transportadora> {

    private final RegistroAccesoRepository registroRepository;
    private final AuditoriaService auditoriaService;

    public TransportadoraService(TransportadoraRepository repository, RegistroAccesoRepository registroRepository,
            AuditoriaService auditoriaService) {
        super(repository, Transportadora::new, "Transportadora");
        this.registroRepository = registroRepository;
        this.auditoriaService = auditoriaService;
    }

    @Override
    @Transactional
    public NombreResponse crear(NombreRequest request, UserDetails userDetails) {
        NombreResponse creada = super.crear(request);
        auditoriaService.registrar(userDetails, "GESTION_CATALOGOS",
                "Agregó transportadora \"" + creada.nombre() + "\"", null, null);
        return creada;
    }

    @Override
    @Transactional
    public NombreResponse actualizar(Integer id, NombreRequest request, UserDetails userDetails) {
        NombreResponse actualizada = super.actualizar(id, request);
        auditoriaService.registrar(userDetails, "GESTION_CATALOGOS",
                "Modificó transportadora \"" + actualizada.nombre() + "\"", null, null);
        return actualizada;
    }

    @Override
    @Transactional
    public void eliminar(Integer id) {
        registroRepository.desvincularTransportadora(id);
        super.eliminar(id);
    }

    @Override
    @Transactional
    public void eliminar(Integer id, UserDetails userDetails) {
        String nombre = super.obtener(id).nombre();
        eliminar(id);
        auditoriaService.registrar(userDetails, "GESTION_CATALOGOS",
                "Eliminó transportadora \"" + nombre + "\"", null, null);
    }
}