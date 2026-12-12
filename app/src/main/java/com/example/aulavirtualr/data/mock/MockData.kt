package com.example.aulavirtualr.data.mock

import com.example.aulavirtualr.data.model.Activity
import com.example.aulavirtualr.data.model.ActivityDetail
import com.example.aulavirtualr.data.model.ActivityStatus
import com.example.aulavirtualr.data.model.ActivityType
import com.example.aulavirtualr.data.model.Course
import com.example.aulavirtualr.data.model.Resource
import com.example.aulavirtualr.data.model.Week
import java.time.LocalDate
import java.time.LocalDateTime

object MockData {

    const val IS621_ID = "lP0yC2UbtkIe6D"
    const val PERIOD = "20262"

    val courses = listOf(
        Course(
            id = IS621_ID,
            code = "IS-621",
            name = "Ingeniería de Software",
            teacher = "Docente de ejemplo",
            section = "A",
            period = PERIOD,
            participants = 18,
            credits = 4,
            hoursTheory = 2,
            hoursPractice = 2,
            color = 0xFF1E3A8A
        ),
        Course(
            id = "bi-20262",
            code = "BI-701",
            name = "Business Intelligence",
            teacher = "Docente de ejemplo",
            section = "A",
            period = PERIOD,
            participants = 16,
            credits = 4,
            hoursTheory = 2,
            hoursPractice = 2,
            color = 0xFF0F766E
        ),
        Course(
            id = "ra-20262",
            code = "RA-602",
            name = "Realidad Aumentada",
            teacher = "Docente de ejemplo",
            section = "A",
            period = PERIOD,
            participants = 24,
            credits = 4,
            hoursTheory = 2,
            hoursPractice = 2,
            color = 0xFF7C3AED
        ),
        Course(
            id = "pdm2-20262",
            code = "PDM2-801",
            name = "Programación de Dispositivos Móviles II",
            teacher = "Docente de ejemplo",
            section = "A",
            period = PERIOD,
            participants = 22,
            credits = 4,
            hoursTheory = 2,
            hoursPractice = 2,
            color = 0xFFB45309
        ),
        Course(
            id = "pvj1-20262",
            code = "PVJ1-501",
            name = "Programación de Videojuegos I",
            teacher = "Docente de ejemplo",
            section = "A",
            period = PERIOD,
            participants = 18,
            credits = 4,
            hoursTheory = 2,
            hoursPractice = 2,
            color = 0xFFBE123C
        ),
        Course(
            id = "lbn-20262",
            code = "LBN-401",
            name = "Lenguaje de Bajo Nivel",
            teacher = "Docente de ejemplo",
            section = "A",
            period = PERIOD,
            participants = 20,
            credits = 4,
            hoursTheory = 2,
            hoursPractice = 2,
            color = 0xFF0369A1
        )
    )

    val weeks: List<Week> = listOf(
        Week(
            id = 165957,
            number = 1,
            unit = "Unidad 1",
            unitTitle = "Fundamentos de la ingeniería de software",
            topic = "Introducción al curso y fundamentos básicos de la ingeniería",
            outcome = "El estudiante comprenderá la forma de evaluación del curso y los fundamentos básicos de la ingeniería."
        ),
        Week(
            id = 165958,
            number = 2,
            unit = "Unidad 1",
            unitTitle = "Fundamentos de la ingeniería de software",
            topic = "Concepto de ingeniería y filosofía del software",
            outcome = "El estudiante comprenderá y valorará la razón de ser de la ingeniería del software."
        ),
        Week(
            id = 165959,
            number = 3,
            unit = "Unidad 1",
            unitTitle = "Fundamentos de la ingeniería de software",
            topic = "Sistemas sociotécnicos",
            outcome = "El estudiante conocerá los sistemas sociotécnicos, la confiabilidad y la seguridad del software."
        ),
        Week(
            id = 165960,
            number = 4,
            unit = "Unidad 1",
            unitTitle = "Fundamentos de la ingeniería de software",
            topic = "Fundamentos básicos de la ingeniería de software",
            outcome = "El estudiante conocerá los fundamentos básicos de la ingeniería de software."
        ),
        Week(
            id = 165961,
            number = 5,
            unit = "Unidad 1",
            unitTitle = "Fundamentos de la ingeniería de software",
            topic = "Procesos del desarrollo de software",
            outcome = "El estudiante estudiará y comprenderá los procesos del desarrollo de software."
        ),
        Week(
            id = 165962,
            number = 6,
            unit = "Unidad 1",
            unitTitle = "Fundamentos de la ingeniería de software",
            topic = "Primera exposición de la primera unidad",
            outcome = "El estudiante realizará una exposición de un tema seleccionado por el docente."
        ),
        Week(
            id = 165963,
            number = 7,
            unit = "Unidad 1",
            unitTitle = "Fundamentos de la ingeniería de software",
            topic = "Desarrollo ágil del software",
            outcome = "El estudiante analizará la importancia del desarrollo ágil del software."
        ),
        Week(
            id = 165964,
            number = 8,
            unit = "Unidad 1",
            unitTitle = "Fundamentos de la ingeniería de software",
            topic = "Examen de control de lectura y examen de unidad",
            outcome = "El estudiante responderá un examen de conocimientos de la primera unidad.",
            startDate = LocalDate.of(2026, 11, 2),
            endDate = LocalDate.of(2026, 11, 8)
        )
    )

    val weeksByCourse: Map<String, List<Week>> = mapOf(IS621_ID to weeks)

    val activities: List<Activity> = listOf(
        Activity(
            id = 1001,
            weekId = 165957,
            courseId = IS621_ID,
            title = "Journal 1",
            type = ActivityType.TAREA,
            status = ActivityStatus.COMPLETO,
            dueDate = LocalDateTime.of(2026, 9, 30, 18, 17),
            publishedAt = LocalDateTime.of(2026, 8, 27, 23, 30),
            hasResources = true
        ),
        Activity(
            id = 1002,
            weekId = 165958,
            courseId = IS621_ID,
            title = "Journal 2",
            type = ActivityType.TAREA,
            status = ActivityStatus.NO_ENTREGADO,
            dueDate = LocalDateTime.of(2026, 9, 30, 18, 17),
            publishedAt = LocalDateTime.of(2026, 8, 27, 23, 30),
            hasResources = true
        ),
        Activity(
            id = 1003,
            weekId = 165958,
            courseId = IS621_ID,
            title = "Análisis conceptual",
            type = ActivityType.TAREA,
            status = ActivityStatus.COMPLETO,
            dueDate = LocalDateTime.of(2026, 9, 30, 18, 17),
            publishedAt = LocalDateTime.of(2026, 8, 27, 23, 30),
            hasResources = true
        ),
        Activity(
            id = 1004,
            weekId = 165958,
            courseId = IS621_ID,
            title = "CRONOGRAMA DE EVALUACIONES Y ENTREGAS 1RA Unidad",
            type = ActivityType.MATERIAL,
            status = ActivityStatus.VENCIDO,
            dueDate = LocalDateTime.of(2026, 9, 21, 13, 0),
            publishedAt = LocalDateTime.of(2026, 9, 20, 11, 10),
            hasResources = true
        ),
        Activity(
            id = 1005,
            weekId = 165958,
            courseId = IS621_ID,
            title = "Diapositivas",
            type = ActivityType.MATERIAL,
            status = ActivityStatus.VENCIDO,
            dueDate = LocalDateTime.of(2026, 10, 1, 13, 0),
            publishedAt = LocalDateTime.of(2026, 9, 30, 16, 5),
            hasResources = true
        ),
        Activity(
            id = 1006,
            weekId = 165961,
            courseId = IS621_ID,
            title = "Especificación de requisitos de software",
            type = ActivityType.TAREA,
            status = ActivityStatus.PENDIENTE,
            dueDate = LocalDateTime.of(2026, 11, 15, 23, 59),
            publishedAt = LocalDateTime.of(2026, 11, 1, 8, 0),
            hasResources = true
        ),
        Activity(
            id = 1007,
            weekId = 165963,
            courseId = IS621_ID,
            title = "Avance del proyecto integrador",
            type = ActivityType.TAREA,
            status = ActivityStatus.PENDIENTE,
            dueDate = LocalDateTime.of(2026, 11, 12, 18, 0),
            publishedAt = LocalDateTime.of(2026, 11, 1, 8, 0)
        ),
        Activity(
            id = 1008,
            weekId = 165963,
            courseId = IS621_ID,
            title = "Prueba de usabilidad",
            type = ActivityType.TAREA,
            status = ActivityStatus.PENDIENTE,
            dueDate = LocalDateTime.of(2026, 11, 20, 23, 59),
            publishedAt = LocalDateTime.of(2026, 11, 1, 8, 0),
            hasResources = true
        ),
        Activity(
            id = 1009,
            weekId = 165964,
            courseId = IS621_ID,
            title = "Examen de unidad",
            type = ActivityType.EXAMEN,
            status = ActivityStatus.PENDIENTE,
            dueDate = LocalDateTime.of(2026, 11, 27, 10, 0),
            publishedAt = LocalDateTime.of(2026, 11, 1, 8, 0)
        ),
        Activity(
            id = 1010,
            weekId = 165959,
            courseId = IS621_ID,
            title = "Foro: ¿Qué es la ingeniería de software?",
            type = ActivityType.FORO,
            status = ActivityStatus.PENDIENTE,
            dueDate = LocalDateTime.of(2026, 11, 10, 23, 59),
            publishedAt = LocalDateTime.of(2026, 11, 2, 8, 0)
        )
    )

    val resources: List<Resource> = listOf(
        Resource(
            id = 2001,
            activityId = 1001,
            name = "JOURNAL 1 DE SOFTWARE.pdf",
            type = "pdf",
            sizeKb = 58.2,
            address = "AulaVitual/Repositorio/473/1787866001.pdf"
        ),
        Resource(
            id = 2002,
            activityId = 1001,
            name = "RÚBRICA JOURNAL 1.pdf",
            type = "pdf",
            sizeKb = 90.0,
            address = "AulaVitual/Repositorio/473/1787866002.pdf"
        ),
        Resource(
            id = 2003,
            activityId = 1002,
            name = "JOURNAL 2 DE SOFTWARE.pdf",
            type = "pdf",
            sizeKb = 61.964,
            address = "AulaVitual/Repositorio/473/1787866580.pdf"
        ),
        Resource(
            id = 2004,
            activityId = 1003,
            name = "ANÁLISIS CONCEPTUAL.pdf",
            type = "pdf",
            sizeKb = 72.4,
            address = "AulaVitual/Repositorio/473/1787866004.pdf"
        ),
        Resource(
            id = 2005,
            activityId = 1004,
            name = "CRONOGRAMA DE EVALUACIONES.pdf",
            type = "pdf",
            sizeKb = 45.1,
            address = "AulaVitual/Repositorio/473/1787866005.pdf"
        ),
        Resource(
            id = 2006,
            activityId = 1005,
            name = "DIAPOSITIVAS SEMANA 2.pdf",
            type = "pdf",
            sizeKb = 1240.0,
            address = "AulaVitual/Repositorio/473/1787866006.pdf"
        ),
        Resource(
            id = 2007,
            activityId = 1006,
            name = "ESPECIFICACIÓN DE REQUISITOS.pdf",
            type = "pdf",
            sizeKb = 310.5,
            address = "AulaVitual/Repositorio/473/1787866007.pdf"
        ),
        Resource(
            id = 2008,
            activityId = 1008,
            name = "GUÍA DE PRUEBA DE USABILIDAD.pdf",
            type = "pdf",
            sizeKb = 180.3,
            address = "AulaVitual/Repositorio/473/1787866008.pdf"
        )
    )

    val details: Map<Int, ActivityDetail> = listOf(
        1001 to ActivityDetail(
            activity = activities.first { it.id == 1001 },
            descriptionHtml = """
                <p>Elabora un journal de la primera semana del curso.</p>
                <p>Incluye las ideas principales, tus dudas y una reflexión personal sobre la ingeniería de software.</p>
                <p><b>Formato:</b> PDF, máximo 2 páginas.</p>
            """.trimIndent(),
            resources = resources.filter { it.activityId == 1001 }
        ),
        1002 to ActivityDetail(
            activity = activities.first { it.id == 1002 },
            descriptionHtml = "<p>Se debe realizar la actividad en un pdf.</p>",
            resources = resources.filter { it.activityId == 1002 }
        ),
        1003 to ActivityDetail(
            activity = activities.first { it.id == 1003 },
            descriptionHtml = """
                <p>Realiza un análisis conceptual sobre la ingeniería de software.</p>
                <p>Relaciona los conceptos de sistema, proceso, producto y proyecto con un caso real.</p>
                <p><b>Formato:</b> PDF, máximo 3 páginas.</p>
            """.trimIndent(),
            resources = resources.filter { it.activityId == 1003 }
        ),
        1004 to ActivityDetail(
            activity = activities.first { it.id == 1004 },
            descriptionHtml = """
                <p><b>Cronograma de evaluaciones y entregas de la primera unidad:</b></p>
                <ul>
                    <li><b>Exposición:</b> martes 13 de octubre.</li>
                    <li><b>Examen de control de lectura:</b> martes 27 de octubre.</li>
                    <li><b>Examen de primera unidad:</b> martes 27 de octubre.</li>
                </ul>
                <p>Revisa el material de lectura publicado en el aula virtual.</p>
            """.trimIndent(),
            resources = resources.filter { it.activityId == 1004 }
        ),
        1005 to ActivityDetail(
            activity = activities.first { it.id == 1005 },
            descriptionHtml = "<p>Se presentan las diapositivas de la semana 2.</p>",
            resources = resources.filter { it.activityId == 1005 }
        ),
        1006 to ActivityDetail(
            activity = activities.first { it.id == 1006 },
            descriptionHtml = """
                <h3>Objetivo</h3>
                <p>Elaborar la especificación de requisitos de software (SRS) del proyecto integrador, aplicando técnicas de elicitación y documentación de requisitos.</p>
                <h3>Entregables</h3>
                <ul>
                    <li>Documento PDF con la especificación de requisitos.</li>
                    <li>Identificación de actores y casos de uso principales.</li>
                    <li>Requisitos funcionales y no funcionales priorizados.</li>
                </ul>
                <h3>Criterios de evaluación</h3>
                <ul>
                    <li>Claridad y completitud de los requisitos.</li>
                    <li>Trazabilidad entre objetivos, actores y casos de uso.</li>
                    <li>Uso correcto del formato y de la rúbrica.</li>
                </ul>
                <p><b>Formato:</b> PDF, máximo 10 páginas.</p>
            """.trimIndent(),
            resources = resources.filter { it.activityId == 1006 }
        ),
        1007 to ActivityDetail(
            activity = activities.first { it.id == 1007 },
            descriptionHtml = """
                <p>Presenta el avance del proyecto integrador correspondiente a la semana 7.</p>
                <p>Incluye el estado de los requisitos, el modelado y las decisiones pendientes.</p>
                <p><b>Formato:</b> PDF o presentación, según lo indicado por el docente.</p>
            """.trimIndent(),
            resources = emptyList()
        ),
        1008 to ActivityDetail(
            activity = activities.first { it.id == 1008 },
            descriptionHtml = """
                <p>Aplica una prueba de usabilidad a una aplicación móvil.</p>
                <p>Define tareas, participantes, métricas y conclusiones.</p>
                <p><b>Formato:</b> PDF, máximo 5 páginas.</p>
            """.trimIndent(),
            resources = resources.filter { it.activityId == 1008 }
        ),
        1009 to ActivityDetail(
            activity = activities.first { it.id == 1009 },
            descriptionHtml = """
                <p>Examen de la primera unidad.</p>
                <p>Incluye los temas de fundamentos, procesos y desarrollo ágil del software.</p>
            """.trimIndent(),
            resources = emptyList()
        ),
        1010 to ActivityDetail(
            activity = activities.first { it.id == 1010 },
            descriptionHtml = """
                <p>Participa en el foro respondiendo la pregunta planteada por el docente.</p>
                <p>Lee las respuestas de tus compañeros y aporta al menos una reflexión adicional.</p>
            """.trimIndent(),
            resources = emptyList()
        )
    ).toMap()

    val currentWeek: Week = weeks.first { it.number == 8 }
}
