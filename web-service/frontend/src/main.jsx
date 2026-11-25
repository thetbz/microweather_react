import React, { useEffect, useState } from "react";
import { createRoot } from "react-dom/client";
import "./style.css";

function iconFor(description) {
  const text = description.toLowerCase();
  if (text.includes("tormenta")) return "⛈";
  if (text.includes("nieve")) return "❄";
  if (text.includes("lluvia") || text.includes("llovizna") || text.includes("chubasco")) return "🌧";
  if (text.includes("niebla")) return "🌫";
  if (text.includes("nuboso") || text.includes("nublado")) return "☁";
  return "☀";
}

function compassDirection(degrees) {
  return ["N", "NE", "E", "SE", "S", "SW", "W", "NW"][Math.round(degrees / 45) % 8];
}

function dateFor(day) {
  return new Date(`${day.date}T12:00:00Z`);
}

function formatDay(day, options) {
  return new Intl.DateTimeFormat("es", { ...options, timeZone: "UTC" }).format(dateFor(day));
}

function locationLabel(location) {
  return [location.name, location.admin1, location.country]
    .filter((part, index, parts) => part && parts.indexOf(part) === index)
    .join(", ");
}

function numericLabel(value) {
  return Number(value || 0).toLocaleString("es-ES", { maximumFractionDigits: 1 });
}

function WeatherChart({ title, ariaLabel, series, days, suffix }) {
  const width = 900;
  const height = 320;
  const left = 58;
  const right = 22;
  const top = 62;
  const bottom = 58;
  const plotHeight = height - top - bottom;
  const values = series.flatMap((item) => item.values.map((value) => Number(value) || 0));
  let minimum = Math.min(...values);
  let maximum = Math.max(...values);

  if (suffix === "%") {
    minimum = 0;
    maximum = 100;
  } else if (minimum === maximum) {
    minimum -= 1;
    maximum += 1;
  } else {
    const padding = (maximum - minimum) * 0.1;
    minimum -= padding;
    maximum += padding;
  }

  const x = (index) => left + index * (width - left - right) / Math.max(days.length - 1, 1);
  const y = (value) => top + (maximum - value) * plotHeight / (maximum - minimum);

  return (
    <article className="chart-card">
      <h3 className="chart-title">{title}</h3>
      <svg className="chart" viewBox={`0 0 ${width} ${height}`} role="img" aria-label={ariaLabel}>
        {[0, 1, 2].map((index) => {
          const gridY = top + index * plotHeight / 2;
          const tick = maximum - index * (maximum - minimum) / 2;
          return (
            <g key={`grid-${index}`}>
              <line x1={left} y1={gridY} x2={width - right} y2={gridY} className="chart-grid" />
              <text x={left - 8} y={gridY + 6} textAnchor="end">
                {numericLabel(tick)}{suffix}
              </text>
            </g>
          );
        })}
        {series.map((item, seriesIndex) => {
          const points = item.values
            .map((value, pointIndex) => `${x(pointIndex)},${y(Number(value) || 0)}`)
            .join(" ");
          const labelOffset = seriesIndex === 0 ? -13 : 22;

          return (
            <g key={item.label}>
              <circle cx={left + seriesIndex * 220} cy="17" r="6" fill={item.color} />
              <text x={left + seriesIndex * 220 + 12} y="23">{item.label}</text>
              <polyline points={points} fill="none" stroke={item.color} className="chart-line" />
              {item.values.map((rawValue, pointIndex) => {
                const value = Number(rawValue) || 0;
                const pointY = y(value);
                return (
                  <g key={`${item.label}-${pointIndex}`}>
                    <circle cx={x(pointIndex)} cy={pointY} r="5" fill={item.color} />
                    <text
                      className="chart-value"
                      x={x(pointIndex)}
                      y={pointY + labelOffset}
                      textAnchor="middle"
                    >
                      {numericLabel(value)}{suffix}
                    </text>
                  </g>
                );
              })}
            </g>
          );
        })}
        {days.map((day, index) => (
          <text key={day.date} x={x(index)} y={height - 8} textAnchor="middle">
            {formatDay(day, { weekday: "short" })}
          </text>
        ))}
      </svg>
    </article>
  );
}

function WeatherApp() {
  const [city, setCity] = useState("");
  const [selectedLocation, setSelectedLocation] = useState(null);
  const [suggestions, setSuggestions] = useState([]);
  const [suggestionsOpen, setSuggestionsOpen] = useState(false);
  const [suggestionsLoading, setSuggestionsLoading] = useState(false);
  const [suggestionsError, setSuggestionsError] = useState("");
  const [activeSuggestion, setActiveSuggestion] = useState(-1);
  const [weather, setWeather] = useState(null);
  const [selectedDay, setSelectedDay] = useState(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    const query = city.trim();
    if (selectedLocation || query.length < 2) {
      setSuggestions([]);
      setSuggestionsOpen(false);
      setSuggestionsLoading(false);
      setSuggestionsError("");
      return undefined;
    }

    const controller = new AbortController();
    const timeout = setTimeout(async () => {
      setSuggestionsLoading(true);
      setSuggestionsError("");
      try {
        const response = await fetch(`/api/locations?name=${encodeURIComponent(query)}`, {
          signal: controller.signal
        });
        const data = await response.json();
        if (!response.ok) {
          throw new Error(data.error || "No se pudieron cargar las sugerencias.");
        }
        setSuggestions(Array.isArray(data.results) ? data.results : []);
        setSuggestionsOpen(true);
      } catch (requestError) {
        if (requestError.name !== "AbortError") {
          setSuggestions([]);
          setSuggestionsError(requestError.message || "No se pudieron cargar las sugerencias.");
          setSuggestionsOpen(true);
        }
      } finally {
        if (!controller.signal.aborted) setSuggestionsLoading(false);
      }
    }, 250);

    return () => {
      clearTimeout(timeout);
      controller.abort();
    };
  }, [city, selectedLocation]);

  function chooseLocation(location) {
    setSelectedLocation(location);
    setCity(locationLabel(location));
    setSuggestions([]);
    setSuggestionsOpen(false);
    setSuggestionsError("");
    setActiveSuggestion(-1);
  }

  function handleSuggestionKeyDown(event) {
    if (!suggestionsOpen || suggestions.length === 0) {
      if (event.key === "Escape") setSuggestionsOpen(false);
      return;
    }
    if (event.key === "ArrowDown") {
      event.preventDefault();
      setActiveSuggestion((index) => (index + 1) % suggestions.length);
    } else if (event.key === "ArrowUp") {
      event.preventDefault();
      setActiveSuggestion((index) => (index <= 0 ? suggestions.length - 1 : index - 1));
    } else if (event.key === "Enter" && activeSuggestion >= 0) {
      event.preventDefault();
      chooseLocation(suggestions[activeSuggestion]);
    } else if (event.key === "Escape") {
      setSuggestionsOpen(false);
    }
  }

  async function search(event) {
    event.preventDefault();
    const searchCity = selectedLocation ? selectedLocation.name : city.trim();
    if (!searchCity) return;

    setLoading(true);
    setError("");
    setSelectedDay(null);
    setSuggestionsOpen(false);
    try {
      const parameters = new URLSearchParams({ city: searchCity });
      if (selectedLocation) {
        parameters.set("latitude", selectedLocation.latitude);
        parameters.set("longitude", selectedLocation.longitude);
        if (selectedLocation.admin1) parameters.set("region", selectedLocation.admin1);
        if (selectedLocation.country) parameters.set("country", selectedLocation.country);
      }
      const query = `?${parameters.toString()}`;
      const loadService = async (service) => {
        const response = await fetch(`/api/${service}${query}`);
        const data = await response.json();
        if (!response.ok) {
          throw new Error(data.error || `No se pudo consultar el servicio de ${service}.`);
        }
        return data;
      };
      const [temperature, precipitation, wind] = await Promise.all([
        loadService("temperature"),
        loadService("precipitation"),
        loadService("wind")
      ]);
      setWeather({ temperature, precipitation, wind });
    } catch (requestError) {
      setWeather(null);
      setError(requestError.message || "Ocurrió un error. Inténtalo de nuevo.");
    } finally {
      setLoading(false);
    }
  }

  const temperature = weather?.temperature;
  const precipitation = weather?.precipitation;
  const wind = weather?.wind;
  const selectedTemperature = selectedDay === null ? null : temperature.daily[selectedDay];
  const selectedPrecipitation = selectedDay === null ? null : precipitation.daily[selectedDay];
  const selectedWind = selectedDay === null ? null : wind.daily[selectedDay];
  const forecastDays = temperature?.daily ?? [];

  return (
    <main>
      <header className="site-header">
        <div className="brand-mark" aria-hidden="true">☀</div>
        <div>
          <p className="brand">MicroWeather</p>
          <p className="tagline">El tiempo, dondequiera que estés</p>
        </div>
      </header>

      <section className="intro">
        <h1>Consulta el tiempo</h1>
        <p>Busca una ciudad para ver las condiciones actuales y la previsión de cinco días.</p>
      </section>

      <div
        className="search-area"
        onBlur={(event) => {
          if (!event.currentTarget.contains(event.relatedTarget)) setSuggestionsOpen(false);
        }}
      >
        <form className="search-form" onSubmit={search}>
          <input
            type="search"
            maxLength="180"
            placeholder="Por ejemplo, Madrid o Tokio"
            aria-label="Nombre de la ciudad"
            role="combobox"
            aria-autocomplete="list"
            aria-expanded={suggestionsOpen}
            aria-controls="city-suggestions"
            aria-activedescendant={activeSuggestion >= 0 ? `city-option-${activeSuggestion}` : undefined}
            value={city}
            onFocus={() => {
              if (suggestions.length > 0) setSuggestionsOpen(true);
            }}
            onKeyDown={handleSuggestionKeyDown}
            onChange={(event) => {
              setCity(event.target.value);
              setSelectedLocation(null);
              setSuggestionsOpen(true);
              setActiveSuggestion(-1);
            }}
            required
          />
          <button type="submit" disabled={loading}>
            {loading ? "Buscando..." : "Buscar"}
          </button>
        </form>
        {suggestionsOpen && (
          <div className="suggestions-panel" id="city-suggestions">
            {suggestionsLoading && <p className="suggestion-message">Buscando ciudades...</p>}
            {suggestionsError && <p className="suggestion-message">{suggestionsError}</p>}
            {!suggestionsLoading && !suggestionsError && suggestions.length === 0
              && city.trim().length >= 2 && (
                <p className="suggestion-message">No se encontraron ciudades.</p>
              )}
            {suggestions.length > 0 && (
              <ul className="suggestions-list" role="listbox" aria-label="Ciudades sugeridas">
                {suggestions.map((location, index) => (
                  <li key={location.id ?? `${location.name}-${location.latitude}-${location.longitude}`}>
                    <button
                      id={`city-option-${index}`}
                      className="suggestion-option"
                      type="button"
                      role="option"
                      aria-label={locationLabel(location)}
                      aria-selected={activeSuggestion === index}
                      onMouseDown={(event) => event.preventDefault()}
                      onClick={() => chooseLocation(location)}
                    >
                      <span>{location.name}</span>
                      <small>{[location.admin1, location.country].filter(Boolean).join(", ")}</small>
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </div>
        )}
      </div>

      <div className="message" role="status" aria-live="polite">{error}</div>

      {weather && (
        <section className="results" aria-live="polite">
          <section className="current">
            {selectedTemperature && (
              <div className="selected-day-row">
                <p className="selected-day-label">
                  Día {formatDay(selectedTemperature, { day: "numeric", month: "long" })}
                </p>
                <button className="back-today" type="button" onClick={() => setSelectedDay(null)}>
                  Volver a hoy
                </button>
              </div>
            )}
            <p className="location">
              {[temperature.location.name, temperature.location.region, temperature.location.country]
                .filter(Boolean)
                .join(", ")}
            </p>
            <p className="timezone">{temperature.timezone}</p>
            <div className="now">
              <div>
                <div className="temperature">
                  {Math.round(selectedTemperature?.high ?? temperature.current.temperature)}°
                </div>
                <div className="condition">
                  {selectedTemperature?.description ?? temperature.current.description}
                </div>
              </div>
              <div className="sun-icon" aria-hidden="true">
                {iconFor(selectedTemperature?.description ?? temperature.current.description)}
              </div>
            </div>
            <div className="stats">
              <div className="stat">
                <span>{selectedTemperature ? "Mínima del día" : "Sensación térmica"}</span>
                <strong>
                  {selectedTemperature
                    ? `${Math.round(selectedTemperature.low)}°C`
                    : `${Math.round(temperature.current.feelsLike)}°C`}
                </strong>
              </div>
              <div className="stat">
                <span>{selectedPrecipitation ? "Probabilidad de lluvia" : "Humedad"}</span>
                <strong>
                  {selectedPrecipitation
                    ? `${selectedPrecipitation.chance ?? 0}%`
                    : `${temperature.current.humidity}%`}
                </strong>
              </div>
              <div className="stat">
                <span>{selectedWind ? "Viento máximo" : "Viento"}</span>
                <strong>
                  {selectedWind
                    ? `${Math.round(selectedWind.maxSpeed)} km/h`
                    : `${Math.round(wind.current.speed)} km/h ${compassDirection(wind.current.direction)} · rachas ${Math.round(wind.current.gusts)} km/h`}
                </strong>
              </div>
              <div className="stat">
                <span>Precipitación</span>
                <strong>
                  {selectedPrecipitation
                    ? `${selectedPrecipitation.amount ?? 0} mm`
                    : `${precipitation.current.precipitation} mm`}
                </strong>
              </div>
            </div>
          </section>

          <h2 className="section-heading">Gráficas por servicio</h2>
          <div className="charts">
            <WeatherChart
              title="Temperatura (°C)"
              ariaLabel="Gráfica de temperaturas máxima y mínima"
              series={[
                { label: "Máxima", color: "#e58b3a", values: forecastDays.map((day) => day.high) },
                { label: "Mínima", color: "#438bd2", values: forecastDays.map((day) => day.low) }
              ]}
              days={forecastDays}
              suffix="°"
            />
            <WeatherChart
              title="Probabilidad de lluvia (%)"
              ariaLabel="Gráfica de probabilidad de precipitación"
              series={[
                { label: "Probabilidad", color: "#438bd2", values: precipitation.daily.map((day) => day.chance) }
              ]}
              days={forecastDays}
              suffix="%"
            />
            <WeatherChart
              title="Viento máximo (km/h)"
              ariaLabel="Gráfica de velocidad máxima del viento"
              series={[
                { label: "Velocidad", color: "#40a786", values: wind.daily.map((day) => day.maxSpeed) }
              ]}
              days={forecastDays}
              suffix=" km/h"
            />
          </div>

          <h2 className="section-heading">Previsión de 5 días</h2>
          <p className="forecast-hint">Selecciona un día para consultar sus datos en el panel principal.</p>
          <div className="days">
            {forecastDays.map((day, index) => {
              const rain = precipitation.daily[index];
              const breeze = wind.daily[index];
              const isSelected = selectedDay === index;
              return (
                <button
                  className={`day${isSelected ? " selected" : ""}`}
                  type="button"
                  key={day.date}
                  aria-pressed={isSelected}
                  onClick={() => {
                    setSelectedDay(index);
                    document.querySelector(".current")?.scrollIntoView({ behavior: "smooth", block: "start" });
                  }}
                >
                  <span className="day-name">
                    {formatDay(day, { weekday: "short" })} {formatDay(day, { day: "numeric", month: "short" })}
                  </span>
                  <span className="day-icon" aria-hidden="true">{iconFor(day.description)}</span>
                  <span className="day-desc">{day.description}</span>
                  <span className="temps">
                    {Math.round(day.high)}°<span>{Math.round(day.low)}°</span>
                  </span>
                  <span className="rain">Lluvia {rain.chance ?? 0}% · {rain.amount ?? 0} mm</span>
                  <span className="wind-forecast">Viento hasta {Math.round(breeze.maxSpeed)} km/h</span>
                </button>
              );
            })}
          </div>
        </section>
      )}

      <footer>Datos meteorológicos: Open-Meteo</footer>
    </main>
  );
}

createRoot(document.getElementById("root")).render(<WeatherApp />);
