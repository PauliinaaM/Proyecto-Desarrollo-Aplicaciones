package cl.duoc.mpazpro.data.repository

import cl.duoc.mpazpro.data.local.MPazDatabase
import cl.duoc.mpazpro.data.local.entity.AsignacionDetalle
import cl.duoc.mpazpro.data.local.entity.AsignacionEntity
import cl.duoc.mpazpro.data.local.entity.ContenidoEntity
import cl.duoc.mpazpro.data.local.entity.ContenidoVistoEntity
import cl.duoc.mpazpro.data.local.entity.HistorialEntity
import cl.duoc.mpazpro.data.local.entity.IntentoEntity
import cl.duoc.mpazpro.data.local.entity.PreguntaEntity
import cl.duoc.mpazpro.data.local.entity.ProgresoEntity
import cl.duoc.mpazpro.data.local.entity.RespuestaEntity
import cl.duoc.mpazpro.data.local.entity.UsuarioEntity
import cl.duoc.mpazpro.domain.model.Rol
import cl.duoc.mpazpro.domain.rules.Habilitacion
import cl.duoc.mpazpro.domain.rules.PoliticaIntentos
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

/** Sesión en memoria. El rol de la sesión decide qué rutas y datos se pueden ver. */
class SesionRepository {
    private val _usuario = MutableStateFlow<UsuarioEntity?>(null)
    val usuario: StateFlow<UsuarioEntity?> = _usuario.asStateFlow()

    fun iniciar(u: UsuarioEntity) { _usuario.value = u }
    fun cerrar() { _usuario.value = null }

    /** Bloqueo de seguridad: lanza si el rol actual no está autorizado. */
    fun exigirRol(vararg roles: Rol): UsuarioEntity {
        val u = _usuario.value ?: throw SecurityException("Sesión no iniciada")
        if (u.rol !in roles) throw SecurityException("El rol ${u.rol.etiqueta} no tiene acceso a esta sección")
        return u
    }
}

sealed interface ResultadoLogin {
    data class Exito(val usuario: UsuarioEntity) : ResultadoLogin
    data object PinIncorrecto : ResultadoLogin
}

class AuthRepository(private val db: MPazDatabase, private val sesion: SesionRepository) {
    val perfiles: Flow<List<UsuarioEntity>> get() = db.usuarioDao().observarTodos()

    suspend fun ingresar(usuarioId: Long, pin: String): ResultadoLogin {
        val u = db.usuarioDao().porId(usuarioId) ?: return ResultadoLogin.PinIncorrecto
        return if (u.pin == pin) {
            sesion.iniciar(u); ResultadoLogin.Exito(u)
        } else ResultadoLogin.PinIncorrecto
    }

    suspend fun usuario(id: Long) = db.usuarioDao().porId(id)
    fun estudiantesDeCurso(curso: String) = db.usuarioDao().observarPorRolYCurso(Rol.ESTUDIANTE, curso)
}

class AsignacionRepository(private val db: MPazDatabase, private val sesion: SesionRepository) {
    private val dao get() = db.asignacionDao()

    fun deDocente(docenteId: Long): Flow<List<AsignacionDetalle>> = dao.observarDeDocente(docenteId)
    fun vigentesDeCurso(curso: String): Flow<List<AsignacionDetalle>> =
        dao.observarVigentesDeCurso(curso, LocalDate.now().toEpochDay())

    suspend fun porId(id: Long) = dao.porId(id)
    suspend fun vigentesMismoOa(curso: String, oaId: Long) =
        dao.contarVigentesMismoOa(curso, oaId, LocalDate.now().toEpochDay())

    suspend fun crear(oaId: Long, curso: String, desde: LocalDate, hasta: LocalDate, maxIntentos: Int): Long {
        val docente = sesion.exigirRol(Rol.DOCENTE)
        val oa = requireNotNull(db.curriculoDao().oaDetalle(oaId)) { "El objetivo ya no existe" }
        require(oa.unidadEstado.visibleParaDocente) { "La unidad no está autorizada por UTP" }
        val id = dao.insertar(
            AsignacionEntity(
                oaId = oaId, docenteId = docente.id, curso = curso, desdeEpochDay = desde.toEpochDay(),
                hastaEpochDay = hasta.toEpochDay(), maxIntentos = maxIntentos, creadaEn = System.currentTimeMillis(),
            ),
        )
        db.historialDao().registrar(
            HistorialEntity(0, "Asignación", id, "OA ${oa.codigo} asignado a $curso ($maxIntentos intentos)", docente.id, System.currentTimeMillis()),
        )
        return id
    }
}

class EvaluacionRepository(private val db: MPazDatabase, private val sesion: SesionRepository) {
    private val dao get() = db.evaluacionDao()

    fun progreso(estudianteId: Long) = dao.observarProgreso(estudianteId)
    fun contenidosVistos(estudianteId: Long) = dao.observarContenidosVistos(estudianteId)
    fun intentosObservados(estudianteId: Long) = dao.observarIntentosDe(estudianteId)

    /** Guardado en tiempo real: se llama en cada respuesta de práctica. */
    suspend fun guardarRespuestaPractica(pregunta: PreguntaEntity, correcta: Boolean) {
        val est = sesion.exigirRol(Rol.ESTUDIANTE)
        dao.guardarProgreso(ProgresoEntity(est.id, pregunta.id, pregunta.oaId, correcta, System.currentTimeMillis()))
    }

    suspend fun marcarContenidoVisto(c: ContenidoEntity) {
        val est = sesion.exigirRol(Rol.ESTUDIANTE)
        dao.marcarContenidoVisto(ContenidoVistoEntity(est.id, c.id, c.oaId, System.currentTimeMillis()))
    }

    suspend fun verificarHabilitacion(asignacion: AsignacionEntity): Habilitacion {
        val est = sesion.exigirRol(Rol.ESTUDIANTE)
        return PoliticaIntentos.verificar(
            usados = dao.intentosUsados(est.id, asignacion.id), maximo = asignacion.maxIntentos,
            hoy = LocalDate.now(), desde = LocalDate.ofEpochDay(asignacion.desdeEpochDay),
            hasta = LocalDate.ofEpochDay(asignacion.hastaEpochDay),
        )
    }

    /**
     * Registra la prueba final. Vuelve a verificar los intentos justo antes de
     * guardar, para que el límite no se pueda saltar (ej. doble toque).
     */
    suspend fun rendirPrueba(asignacion: AsignacionEntity, respuestas: Map<PreguntaEntity, Int>): Long {
        val est = sesion.exigirRol(Rol.ESTUDIANTE)
        val hab = verificarHabilitacion(asignacion)
        check(hab is Habilitacion.Permitida) { (hab as Habilitacion.Bloqueada).motivo }
        val detalle = respuestas.map { (p, sel) ->
            RespuestaEntity(intentoId = 0, preguntaId = p.id, indiceSeleccionado = sel, correcta = sel == p.indiceCorrecto)
        }
        return dao.registrarIntento(
            IntentoEntity(
                estudianteId = est.id, asignacionId = asignacion.id, oaId = asignacion.oaId, numero = hab.intentoNumero,
                puntaje = respuestas.entries.filter { it.value == it.key.indiceCorrecto }.sumOf { it.key.puntaje },
                puntajeMaximo = respuestas.keys.sumOf { it.puntaje }, rendidoEn = System.currentTimeMillis(),
            ),
            detalle,
        )
    }

    suspend fun intento(id: Long) = dao.intentoPorId(id)
    suspend fun respuestasDe(intentoId: Long) = dao.respuestasDe(intentoId)
    suspend fun intentosDe(estudianteId: Long): List<IntentoEntity> = dao.intentosDe(estudianteId)
    suspend fun progresoEnOa(estudianteId: Long, oaId: Long) = dao.progresoEnOa(estudianteId, oaId)
}
