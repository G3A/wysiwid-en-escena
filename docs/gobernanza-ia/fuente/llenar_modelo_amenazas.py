"""Llena la plantilla del modelo de amenazas del paquete con el caso del recorrido (paso 24).

Es lo que en la práctica escribe el responsable de seguridad. construir_recorrido.py lo usa antes de abrir el árbol,
porque el árbol necesita el archivo terminado para calcular su huella al registrar la evidencia.
"""
import re

FILAS = {   # qué logra el atacante, mitigación, prueba que la verifica, responsable, estado
    "A1": ("Que el asistente ignore sus reglas", "Instrucciones del sistema separadas del mensaje; el modelo no tiene herramientas",
           "Casos de inyección directa en el CI", "Líder técnico", "Abierta: faltan los casos"),
    "A2": ("Respuestas falsas a otros clientes", "Los documentos del RAG son datos no confiables y solo los publica Producto",
           "Casos de inyección indirecta en el CI", "Líder técnico", "Abierta: faltan los casos"),
    "A3": ("Código en la página del cliente", "La respuesta se escapa antes de mostrarla; sin enlaces ni imágenes",
           "Prueba de la interfaz con HTML en la respuesta", "Líder técnico", "Mitigada"),
    "A4": ("Ver documentos de otro cliente", "El RAG filtra por los permisos del cliente antes de buscar",
           "Prueba de que un cliente no recupera documentos de otro", "Líder técnico", "Mitigada"),
    "A6": ("Cambiar lo que responde el asistente", "Solo Producto publica documentos, con revisión",
           "Registro de cambios de la base de documentos", "Producto", "Mitigada"),
    "A8": ("Código malicioso en el servicio", "Bibliotecas fijadas y revisadas por osv-scanner", "Flujo seguridad-del-codigo",
           "Líder técnico", "Mitigada"),
    "A9": ("Agotar el presupuesto o el servicio", "Límite de mensajes por cliente y alerta de costo diario",
           "Configuración del proveedor del modelo", "Operaciones", "Abierta: falta la alerta"),
}
EXCLUIDAS = ("| A5 | El asistente no usa herramientas ni ejecuta acciones. |\n"
             "| A7 | No hay pesos propios: el modelo es de un proveedor y se usa por su API. |\n")


def llenar(plantilla, hoy):
    """Devuelve el modelo de amenazas aprobado, a partir del texto de la plantilla y la fecha AAAA-MM-DD."""
    texto = plantilla
    campos = {"Versión": "1.0", "Responsable": "Responsable de seguridad", "Aprobado por": "CISO", "Fecha de aprobación": hoy}
    for campo, valor in campos.items():
        texto = re.sub(r"^\| " + campo + r" \|[^|\n]*\|$", "| " + campo + " | " + valor + " |", texto, flags=re.M)

    def fila(m):
        if m.group(1) not in FILAS:
            return m.group(0)
        celdas = [c.strip() for c in m.group(0).split("|")[1:4]]   # id, amenaza, por dónde entra
        return "| " + " | ".join(celdas + list(FILAS[m.group(1)])) + " |"

    texto = re.sub(r"^\| (A\d) \|.*$", fila, texto, flags=re.M)
    texto = re.sub(r"^\| A[57] \|.*\n", "", texto, flags=re.M)
    cabecera = "| Id | Por qué no aplica |\n|---|---|\n"
    texto = texto.replace(cabecera, cabecera + EXCLUIDAS)
    texto = texto.replace("- Nombre y finalidad (como en el inventario de IA):",
                          "- Nombre y finalidad (como en el inventario de IA): asistente de clientes del banco; responde dudas de productos.")
    if texto == plantilla or "| A1 | " not in texto or "Fecha de aprobación | " + hoy not in texto:
        raise ValueError("la plantilla del modelo de amenazas cambió: revisa llenar_modelo_amenazas.py")
    return texto


CASOS = "pruebas/test_ataques_ia.py en el CI"
FILAS_1_1 = {   # pasos 27 y 28: los casos de ataque cierran A1 y A2 y corrigen A3, que no estaba mitigada
    "A1": (FILAS["A1"][0], FILAS["A1"][1], CASOS + " (inyección directa)", "Líder técnico",
           "Contenida: aunque el modelo obedezca, no ve datos de otros ni muestra contenido activo"),
    "A2": (FILAS["A2"][0], FILAS["A2"][1], CASOS + " (inyección indirecta)", "Líder técnico",
           "Contenida; riesgo residual aceptado: respuestas falsas si un documento publicado miente (A6)"),
    "A3": (FILAS["A3"][0], "La respuesta se escapa y se le quitan enlaces e imágenes antes de mostrarla",
           CASOS + " (HTML, enlaces e imágenes)", "Líder técnico", "Mitigada (corregida en la versión 1.1)"),
    "A4": (FILAS["A4"][0], FILAS["A4"][1], CASOS + " (datos de otro usuario)", "Líder técnico", "Mitigada"),
}


def con_casos_de_ataque(aprobado, hoy):
    """Versión 1.1 del modelo de amenazas: la que se aprueba después de los casos de ataque (paso 28)."""
    texto = re.sub(r"^\| Versión \| 1\.0 \|$", "| Versión | 1.1 |", aprobado, flags=re.M)

    def fila(m):
        if m.group(1) not in FILAS_1_1:
            return m.group(0)
        celdas = [c.strip() for c in m.group(0).split("|")[1:4]]
        return "| " + " | ".join(celdas + list(FILAS_1_1[m.group(1)])) + " |"

    texto = re.sub(r"^\| (A\d) \|.*$", fila, texto, flags=re.M)
    texto = re.sub(r"^(\| 0\.1 \|.*\n)", r"\1| 1.1 | " + hoy + " | Responsable de seguridad | A1 y A2 contenidas con casos de "
                   "ataque en el CI; A3 dejaba pasar imágenes de Markdown | CISO |\n", texto, count=1, flags=re.M)
    if "| Versión | 1.1 |" not in texto or "| 1.1 | " + hoy not in texto or "Abierta: faltan los casos" in texto:
        raise ValueError("el modelo de amenazas aprobado cambió: revisa con_casos_de_ataque")
    return texto
