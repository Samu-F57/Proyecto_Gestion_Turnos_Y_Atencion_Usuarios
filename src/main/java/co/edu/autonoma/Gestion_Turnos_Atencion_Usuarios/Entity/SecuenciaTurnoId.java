
package co.edu.autonoma.Gestion_Turnos_Atencion_Usuarios.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;
import lombok.Getter;

@Embeddable
@Getter
public class SecuenciaTurnoId implements Serializable {

    private static final long serialVersionUID = 1L;

    @Column(name = "servicio_id")
    private Long servicioId;

    @Column(name = "fecha_operativa")
    private LocalDate fechaOperativa;

    // Constructor vacío requerido por JPA
    public SecuenciaTurnoId() {
    }

    // Constructor con parámetros
    public SecuenciaTurnoId(Long servicioId, LocalDate fechaOperativa) {
        this.servicioId = servicioId;
        this.fechaOperativa = fechaOperativa;
    }

    // Comparación de objetos
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }

        if (!(o instanceof SecuenciaTurnoId otro)) {
            return false;
        }

        return Objects.equals(servicioId, otro.servicioId)
                && Objects.equals(fechaOperativa, otro.fechaOperativa);
    }

    // Generación del código hash
    @Override
    public int hashCode() {
        return Objects.hash(servicioId, fechaOperativa);
    }
}
