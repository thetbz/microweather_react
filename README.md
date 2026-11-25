# MicroWeather

Aplicación meteorológica sencilla en Java y React, organizada en cuatro servicios:

- **web-service** (`http://localhost:8080`): interfaz web y pasarela para el navegador.
- **temperature-service** (`http://localhost:8081`): temperaturas, sensación térmica, humedad y estado del cielo.
- **precipitation-service** (`http://localhost:8082`): precipitación actual, acumulada y probabilidad de lluvia.
- **wind-service** (`http://localhost:8083`): velocidad, dirección y rachas de viento.

El proyecto usa Maven multimódulo: `common` comparte el cliente de Open-Meteo y cada servicio tiene su propio módulo. La interfaz en React solicita los tres servicios meteorológicos en paralelo.

La interfaz muestra una gráfica a ancho completo para cada servicio, con el valor numérico junto a cada punto. El buscador sugiere ciudades mientras escribes y conserva la localidad elegida. Al seleccionar una previsión de cinco días, el panel muestra **Día X de [mes]** junto a **Volver a hoy**.

Los datos se obtienen de [Open-Meteo](https://open-meteo.com/), que proporciona geocodificación global y previsiones basadas en modelos de servicios meteorológicos nacionales. No hace falta una clave API para uso no comercial.

## Requisitos

- JDK 21 o superior
- PowerShell en Windows
- Conexión a Internet

## Ejecutar

Desde esta carpeta, ejecuta:

```powershell
.\run.cmd
```

Abre `http://localhost:8080` en el navegador. Para detener los cuatro servicios, pulsa `Ctrl+C`.

El lanzador usa Maven Wrapper para compilar todos los módulos, instalar Node.js y construir el frontend React antes de iniciar los cuatro servicios. Maven y Node se descargan automáticamente la primera vez. También puedes compilar el proyecto directamente:

```powershell
.\mvnw.cmd clean package
```

## API

Cada servicio meteorológico tiene su propio endpoint:

- `GET http://localhost:8081/temperature?city=Madrid`
- `GET http://localhost:8082/precipitation?city=Madrid`
- `GET http://localhost:8083/wind?city=Madrid`

`GET /health` esta disponible en cada servicio.

Las unidades son grados Celsius, kilometros por hora y milimetros. La disponibilidad de las previsiones depende del proveedor de datos.
