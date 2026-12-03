const osmStyle = {
    version: 8,
    sources: {
        'osm-raster-tiles': {
            type: 'raster',
            tiles: [
                'https://tile.openstreetmap.org/{z}/{x}/{y}.png'
            ],
            tileSize: 256,
            attribution: '&copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener noreferrer">OpenStreetMap</a> contributors',
            maxzoom: 19
        }
    },
    layers: [
        {
            id: 'osm-raster-layer',
            type: 'raster',
            source: 'osm-raster-tiles',
            minzoom: 0,
            maxzoom: 19
        }
    ]
};

const map = new maplibregl.Map({
    container: 'map',
    style: osmStyle,
    center: [2.6502, 39.5696], // Palma de Mallorca [longitud, latitud]
    zoom: 14,
    attributionControl: false // Deshabilita el control de atribución
});

// Controles de navegación de MapLibre (zoom +/- y rotación/brújula)
const navControl = new maplibregl.NavigationControl({
    showCompass: true,
    showZoom: true,
    visualizePitch: true
});
map.addControl(navControl, 'top-right');

// Función para cambiar de modo claro a modo oscuro usando filtros CSS sobre OpenStreetMap
window.setDarkMode = function(dark) {
    if (dark) {
        document.body.classList.add('dark-theme');
    } else {
        document.body.classList.remove('dark-theme');
    }
};

// Elemento DOM personalizado para el marcador del usuario (morado Ruteta #A22FFF con pulsación)
function createCustomUserMarkerElement() {
    const el = document.createElement('div');
    el.className = 'user-marker-container';
    el.style.width = '24px';
    el.style.height = '24px';
    el.style.borderRadius = '50%';
    el.style.backgroundColor = '#A22FFF';
    el.style.border = '3px solid #FFFFFF';
    el.style.boxShadow = '0 0 10px rgba(162, 47, 255, 0.7)';
    el.style.cursor = 'pointer';
    return el;
}

let userMarker = null;
let accuracyCircleId = 'accuracy-circle-layer';
let accuracySourceId = 'accuracy-source';
let mapLoaded = false;
let pendingLocation = null;
let isUserDraggingMap = false;

map.on('dragstart', () => {
    isUserDraggingMap = true;
});

// Esperar a que el mapa cargue sus capas para añadir fuentes GeoJSON
map.on('load', () => {
    mapLoaded = true;

    // Crear fuente y capa para el círculo de precisión GPS
    map.addSource(accuracySourceId, {
        type: 'geojson',
        data: {
            type: 'FeatureCollection',
            features: []
        }
    });

    map.addLayer({
        id: 'accuracy-circle-fill',
        type: 'fill',
        source: accuracySourceId,
        paint: {
            'fill-color': '#A22FFF',
            'fill-opacity': 0.15
        }
    });

    map.addLayer({
        id: 'accuracy-circle-stroke',
        type: 'line',
        source: accuracySourceId,
        paint: {
            'line-color': '#A22FFF',
            'line-width': 1.5,
            'line-opacity': 0.6
        }
    });

    // Si había una ubicación pendiente antes de cargar el mapa, procesarla
    if (pendingLocation) {
        window.updateUserLocation(
            pendingLocation.latitude,
            pendingLocation.longitude,
            pendingLocation.accuracy,
            pendingLocation.shouldFly
        );
        pendingLocation = null;
    }
});

// Función matemática para generar un polígono GeoJSON circular dada una coordenada y un radio en metros
function createGeoJSONCircle(center, radiusInMeters, points = 64) {
    const coords = {
        latitude: center[1],
        longitude: center[0]
    };

    const km = Math.max(radiusInMeters, 5) / 1000;
    const ret = [];
    const distanceX = km / (111.320 * Math.cos(coords.latitude * Math.PI / 180));
    const distanceY = km / 110.574;

    for (let i = 0; i < points; i++) {
        const theta = (i / points) * (2 * Math.PI);
        const x = distanceX * Math.cos(theta);
        const y = distanceY * Math.sin(theta);
        ret.push([coords.longitude + x, coords.latitude + y]);
    }
    ret.push(ret[0]);

    return {
        type: 'Feature',
        geometry: {
            type: 'Polygon',
            coordinates: [ret]
        }
    };
}

/**
 * Función global llamada desde Android cada vez que se obtiene o actualiza la ubicación GPS
 * @param {number} latitude
 * @param {number} longitude
 * @param {number} accuracy
 * @param {boolean} [shouldFly=true]
 */
window.updateUserLocation = function(latitude, longitude, accuracy = 10, shouldFly = true) {
    if (!latitude || !longitude) return;

    if (!mapLoaded) {
        pendingLocation = { latitude, longitude, accuracy, shouldFly };
        return;
    }

    const coords = [longitude, latitude];

    // 1. Actualizar o crear el marcador del usuario
    if (!userMarker) {
        const el = createCustomUserMarkerElement();
        userMarker = new maplibregl.Marker({ element: el })
            .setLngLat(coords)
            .setPopup(new maplibregl.Popup({ offset: 15 }).setHTML('<strong>Tu ubicación (GPS)</strong>'))
            .addTo(map);

        map.flyTo({ center: coords, zoom: 16, essential: true });
    } else {
        userMarker.setLngLat(coords);
        // Si el usuario no ha desplazado manualmente el mapa, mantener centrado suave
        if (!isUserDraggingMap && shouldFly) {
            map.panTo(coords, { duration: 1000 });
        }
    }

    // 2. Actualizar el círculo de precisión en el mapa
    try {
        const source = map.getSource(accuracySourceId);
        if (source) {
            const circleFeature = createGeoJSONCircle(coords, accuracy);
            source.setData({
                type: 'FeatureCollection',
                features: [circleFeature]
            });
        }
    } catch (e) {
        console.error('Error actualizando círculo de precisión:', e);
    }
};

// Función para forzar centrado inmediato en la posición del usuario
window.centerOnUser = function() {
    isUserDraggingMap = false; // Restablecer estado de navegación manual
    if (userMarker) {
        const lngLat = userMarker.getLngLat();
        map.flyTo({ center: [lngLat.lng, lngLat.lat], zoom: 16, essential: true });
    } else if (pendingLocation) {
        const coords = [pendingLocation.longitude, pendingLocation.latitude];
        map.flyTo({ center: coords, zoom: 16, essential: true });
    }
};


// ---------------------------------------------------------------------------------------------
// Ruta marcada para realizar (la dibuja Android con window.showRoute / window.clearRoute)
// ---------------------------------------------------------------------------------------------
const ROUTE_SOURCE_ID = 'marked-route-source';
let pendingRoute = null;
let routeStartMarker = null;
let routeEndMarker = null;

function routeDot(color) {
    const el = document.createElement('div');
    el.style.width = '16px';
    el.style.height = '16px';
    el.style.borderRadius = '50%';
    el.style.backgroundColor = color;
    el.style.border = '3px solid #FFFFFF';
    el.style.boxShadow = '0 0 6px rgba(0, 0, 0, 0.4)';
    return el;
}

function removeRouteFromMap() {
    ['marked-route-line', 'marked-route-casing'].forEach((id) => {
        if (map.getLayer(id)) map.removeLayer(id);
    });
    if (map.getSource(ROUTE_SOURCE_ID)) map.removeSource(ROUTE_SOURCE_ID);
    if (routeStartMarker) { routeStartMarker.remove(); routeStartMarker = null; }
    if (routeEndMarker) { routeEndMarker.remove(); routeEndMarker = null; }
}

function drawRoute(coords, color) {
    removeRouteFromMap();
    if (!coords || coords.length < 2) return;

    map.addSource(ROUTE_SOURCE_ID, {
        type: 'geojson',
        data: { type: 'Feature', geometry: { type: 'LineString', coordinates: coords } }
    });
    // Borde blanco debajo para que destaque sobre cualquier fondo del mapa
    map.addLayer({
        id: 'marked-route-casing',
        type: 'line',
        source: ROUTE_SOURCE_ID,
        layout: { 'line-join': 'round', 'line-cap': 'round' },
        paint: { 'line-color': '#FFFFFF', 'line-width': 9, 'line-opacity': 0.9 }
    });
    map.addLayer({
        id: 'marked-route-line',
        type: 'line',
        source: ROUTE_SOURCE_ID,
        layout: { 'line-join': 'round', 'line-cap': 'round' },
        paint: { 'line-color': color || '#7C3AED', 'line-width': 5 }
    });

    routeStartMarker = new maplibregl.Marker({ element: routeDot('#FFFFFF') }).setLngLat(coords[0]).addTo(map);
    routeEndMarker = new maplibregl.Marker({ element: routeDot('#FF5252') }).setLngLat(coords[coords.length - 1]).addTo(map);

    const bounds = coords.reduce(
        (b, c) => b.extend(c),
        new maplibregl.LngLatBounds(coords[0], coords[0])
    );
    isUserDraggingMap = true; // que el GPS no nos devuelva al usuario justo después
    map.fitBounds(bounds, { padding: { top: 110, bottom: 160, left: 40, right: 40 }, duration: 800 });
}

window.showRoute = function(coords, color) {
    if (!mapLoaded) {
        pendingRoute = { coords, color };
        return;
    }
    drawRoute(coords, color);
};

window.clearRoute = function() {
    pendingRoute = null;
    if (mapLoaded) removeRouteFromMap();
};

map.on('load', () => {
    if (pendingRoute) {
        drawRoute(pendingRoute.coords, pendingRoute.color);
        pendingRoute = null;
    }
});
