# NeonTube Downloader 🚀

**NeonTube Downloader** es una potente aplicación de escritorio diseñada para descargar videos y audio de YouTube (y cientos de otros sitios) con una interfaz moderna, oscura y minimalista. Impulsado por el motor de `yt-dlp`, ofrece velocidad, fiabilidad y una experiencia de usuario premium.

![NeonTube UI](docs/screenshot.png) <!-- Asegúrate de tener una captura en esta ruta o actualízala -->

## ✨ Características Principales

-   **Descargas Multi-hilo:** Soporte para hasta 3 descargas simultáneas para maximizar tu ancho de banda.
-   **Análisis Inteligente:** Extrae todos los formatos disponibles (Video, Audio, MP4) de cualquier URL.
-   **Soporte de Listas de Reproducción:** Descarga playlists completas con organización automática en subcarpetas.
-   **Actualizaciones Automáticas:** El motor `yt-dlp` se mantiene actualizado automáticamente para evitar errores de compatibilidad.
-   **Filtros Avanzados:** Filtra por tipo de contenido (Solo MP4, Solo Audio, Solo Video) y calidad (Mejor, Menor).
-   **Interfaz Moderna:** Construida con JavaFX para un rendimiento fluido y un diseño estético.
-   **Portabilidad:** Incluye los binarios necesarios (`yt-dlp.exe` y `ffmpeg.exe`) para funcionar de inmediato.

## 🛠️ Tecnologías Utilizadas

-   **Lenguaje:** Java 21+
-   **Interfaz Gráfica:** JavaFX (FXML)
-   **Motor de Descarga:** [yt-dlp](https://github.com/yt-dlp/yt-dlp)
-   **Procesamiento de Media:** [FFmpeg](https://ffmpeg.org/)

## 🚀 Instalación y Uso

### Requisitos Previos

-   Tener instalado **Java 21** o superior.
-   Sistema Operativo: Windows (actualmente optimizado para este SO).

### Ejecución Rápida

1.  Clona este repositorio o descarga el código fuente.
2.  Ejecuta el archivo `run.bat` ubicado en la raíz del proyecto.
3.  ¡Empieza a descargar tus videos favoritos!

### Cómo usar

1.  Pega la URL del video o playlist en el campo de texto superior.
2.  Haz clic en **Analizar**.
3.  Selecciona el formato deseado del listado generado.
4.  Haz clic en el botón de descarga en la fila correspondiente o usa el botón **Descargar Seleccionados**.
5.  Accede a tus archivos haciendo clic en el botón de la carpeta 📂.

## 📁 Estructura del Proyecto

-   `/src`: Código fuente de la aplicación (MVC pattern).
-   `/lib`: Librerías externas necesarias.
-   `/bin`: Archivos compilados.
-   `/Downloads`: Carpeta por defecto para tus archivos descargados.
-   `yt-dlp.exe`: El motor de descarga.
-   `ffmpeg.exe`: Utilidad para unir flujos de audio y video de alta resolución.

## 🤝 Contribuciones

¡Las contribuciones son bienvenidas! Si tienes ideas para nuevas funcionalidades o encuentras algún error, no dudes en abrir un *issue* o enviar un *pull request*.

---

**Desarrollado con ❤️ para la comunidad de entusiastas de Java.**
