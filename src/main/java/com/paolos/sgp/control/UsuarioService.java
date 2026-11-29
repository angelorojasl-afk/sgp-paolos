package com.paolos.sgp.control;

import com.paolos.sgp.dao.UsuarioDao;
import com.paolos.sgp.util.ApiException;
import com.paolos.sgp.util.Passwords;
import com.paolos.sgp.util.Sesion;
import com.paolos.sgp.util.SesionUsuario;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Control de autenticación y administración de cuentas de usuario (CUS-10). */
@Service
public class UsuarioService {
    private static final Set<String> ROLES_CON_SEDE = Set.of("CAJERO", "COCINA", "ALMACEN", "SUPERVISOR");

    private final UsuarioDao dao;
    private final PasswordEncoder encoder;
    private final AuditoriaService auditoria;

    public UsuarioService(UsuarioDao dao, PasswordEncoder encoder, AuditoriaService auditoria) {
        this.dao = dao;
        this.encoder = encoder;
        this.auditoria = auditoria;
    }

    public record UsuarioCmd(String username, String password, String nombresCompletos,
                             String correo, String rol, Integer idSede) {}

    public SesionUsuario login(String username, String password, HttpServletRequest request) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ingrese usuario y contraseña");
        }
        List<Map<String, Object>> rows = dao.buscarPorUsername(username.trim());
        if (rows.isEmpty() || !encoder.matches(password, (String) rows.get(0).get("password_hash"))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Usuario o contraseña incorrectos");
        }
        Map<String, Object> u = rows.get(0);
        if (!(Boolean) u.get("activo")) {
            throw new ApiException(HttpStatus.FORBIDDEN, "La cuenta está deshabilitada. Contacte al administrador");
        }
        Number sede = (Number) u.get("id_sede");
        SesionUsuario su = new SesionUsuario(
                ((Number) u.get("id_usuario")).intValue(),
                (String) u.get("username"),
                (String) u.get("nombres_completos"),
                (String) u.get("rol"),
                sede == null ? null : sede.intValue(),
                (String) u.get("sede_nombre"),
                (Boolean) u.get("planta"),
                (Boolean) u.get("requiere_cambio_clave"));

        HttpSession old = request.getSession(false);
        if (old != null) old.invalidate();
        request.getSession(true).setAttribute(Sesion.ATTR, su);
        auditoria.registrar(su.idUsuario(), su.idSede(), "LOGIN", "SEGURIDAD", "usuario", su.idUsuario(), null);
        return su;
    }

    @Transactional
    public SesionUsuario cambiarPasswordPropia(SesionUsuario s, String actual, String nueva, HttpSession session) {
        String hash = dao.obtenerPasswordHash(s.idUsuario());
        if (actual == null || !encoder.matches(actual, hash)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "La contraseña actual es incorrecta");
        }
        String err = Passwords.validar(nueva);
        if (err != null) throw new ApiException(HttpStatus.BAD_REQUEST, err);
        if (nueva.equals(actual)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "La nueva contraseña debe ser distinta de la actual");
        }
        dao.actualizarPasswordPropia(s.idUsuario(), encoder.encode(nueva));
        SesionUsuario nuevo = new SesionUsuario(s.idUsuario(), s.username(), s.nombresCompletos(),
                s.rol(), s.idSede(), s.sedeNombre(), s.plantaCentral(), false);
        session.setAttribute(Sesion.ATTR, nuevo);
        auditoria.registrar(s.idUsuario(), s.idSede(), "CAMBIO_PASSWORD", "SEGURIDAD", "usuario", s.idUsuario(), null);
        return nuevo;
    }

    public List<Map<String, Object>> listarUsuarios() {
        return dao.listarTodos();
    }

    @Transactional
    public Map<String, Object> crearUsuario(SesionUsuario admin, UsuarioCmd cmd) {
        String username = cmd.username() == null ? "" : cmd.username().trim();
        if (!username.matches("[A-Za-z0-9._-]{4,40}")) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "El usuario debe tener de 4 a 40 caracteres (letras, números, punto, guion)");
        }
        if (dao.existeUsername(username)) {
            throw new ApiException(HttpStatus.CONFLICT, "El nombre de usuario ya existe");
        }
        String err = Passwords.validar(cmd.password());
        if (err != null) throw new ApiException(HttpStatus.BAD_REQUEST, err);
        String correo = vacioANull(cmd.correo());
        validarDatos(cmd, correo, null);
        Integer idRol = rolId(cmd.rol());
        Integer idSede = ROLES_CON_SEDE.contains(cmd.rol()) ? cmd.idSede() : null;

        Integer id = dao.insertar(username, encoder.encode(cmd.password()),
                cmd.nombresCompletos().trim(), correo, idRol, idSede);
        auditoria.registrar(admin.idUsuario(), admin.idSede(), "CREAR_USUARIO", "USUARIOS",
                "usuario", id, "username=" + username + ", rol=" + cmd.rol());
        return Map.of("id", id, "mensaje", "Usuario creado correctamente");
    }

    @Transactional
    public Map<String, String> editarUsuario(SesionUsuario admin, int idUsuario, UsuarioCmd cmd) {
        String correo = vacioANull(cmd.correo());
        validarDatos(cmd, correo, idUsuario);
        Integer idRol = rolId(cmd.rol());
        Integer idSede = ROLES_CON_SEDE.contains(cmd.rol()) ? cmd.idSede() : null;
        int n = dao.actualizar(idUsuario, cmd.nombresCompletos().trim(), correo, idRol, idSede);
        if (n == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Usuario no encontrado");
        auditoria.registrar(admin.idUsuario(), admin.idSede(), "EDITAR_USUARIO", "USUARIOS",
                "usuario", idUsuario, "rol=" + cmd.rol());
        return Map.of("mensaje", "Usuario actualizado");
    }

    @Transactional
    public Map<String, String> resetPassword(SesionUsuario admin, int idUsuario, String nueva, String confirmacion) {
        if (nueva == null || !nueva.equals(confirmacion)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "La confirmación no coincide con la nueva contraseña");
        }
        String err = Passwords.validar(nueva);
        if (err != null) throw new ApiException(HttpStatus.BAD_REQUEST, err);
        int n = dao.resetPassword(idUsuario, encoder.encode(nueva));
        if (n == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Usuario no encontrado");
        auditoria.registrar(admin.idUsuario(), admin.idSede(), "RESET_PASSWORD", "USUARIOS", "usuario", idUsuario, null);
        return Map.of("mensaje", "Contraseña restablecida. El usuario deberá cambiarla en su próximo inicio de sesión");
    }

    @Transactional
    public Map<String, String> cambiarEstado(SesionUsuario admin, int idUsuario, boolean activo) {
        if (!activo && admin.idUsuario() == idUsuario) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "No puede deshabilitar su propia cuenta");
        }
        int n = dao.cambiarEstado(idUsuario, activo);
        if (n == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Usuario no encontrado");
        auditoria.registrar(admin.idUsuario(), admin.idSede(),
                activo ? "HABILITAR_USUARIO" : "DESHABILITAR_USUARIO", "USUARIOS", "usuario", idUsuario, null);
        return Map.of("mensaje", activo ? "Usuario habilitado" : "Usuario deshabilitado");
    }

    private void validarDatos(UsuarioCmd cmd, String correo, Integer excluirIdUsuario) {
        if (cmd.nombresCompletos() == null || cmd.nombresCompletos().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Ingrese los nombres completos");
        }
        if (correo != null) {
            if (!correo.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "El correo electrónico no es válido");
            }
            if (dao.existeCorreo(correo, excluirIdUsuario)) {
                throw new ApiException(HttpStatus.CONFLICT, "El correo electrónico ya está registrado");
            }
        }
        if (cmd.rol() == null) throw new ApiException(HttpStatus.BAD_REQUEST, "Seleccione un rol");
        if (ROLES_CON_SEDE.contains(cmd.rol())) {
            if (cmd.idSede() == null || !dao.existeSedeActiva(cmd.idSede())) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Este rol requiere una sede válida asignada");
            }
        }
    }

    private Integer rolId(String nombreRol) {
        Integer id = dao.obtenerRolId(nombreRol);
        if (id == null) throw new ApiException(HttpStatus.BAD_REQUEST, "Rol inválido");
        return id;
    }

    private String vacioANull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
