// Inicialización del mapa con Leaflet (centrado en Palma de Mallorca [lat, lng])
const map = L.map('map', {
    zoomControl: false
}).setView([39.5696, 2.6502], 14);

// Añadir controles de zoom arriba a la derecha
L.control.zoom({ position: 'topright' }).addTo(map);

// Posicionar la atribución abajo a la izquierda para no solaparla con el FAB inferior derecho
map.attributionControl.setPosition('bottomleft');

// Capa ráster de OpenStreetMap
const osmLayer = L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
    maxZoom: 19,
    attribution: '&copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener noreferrer">OpenStreetMap</a> contributors'
}).addTo(map);

// Reajuste de dimensiones del mapa Leaflet (usado desde onPageFinished en Android)
window.invalidateMapSize = function() {
    map.invalidateSize();
};

// Función para modo oscuro
window.setDarkMode = function(dark) {
    if (dark) {
        document.body.classList.add('dark-theme');
    } else {
        document.body.classList.remove('dark-theme');
    }
};

let userMarker = null;
let accuracyCircle = null;
let routePolyline = null;
let markedRoutePolyline = null;
let waypointMarkers = [];
let waypointSelectionEnabled = true;

window.setWaypointSelectionEnabled = function(enabled) {
    waypointSelectionEnabled = Boolean(enabled);
};

// --- Dirección de avance (flecha del marcador) ---
let lastHeading = null;        // grados desde el norte, en sentido horario
let lastHeadingFrom = null;    // última posición usada para calcularla a mano

// Rumbo en grados (0 = norte, 90 = este) de a hacia b, ambos [lat, lng].
function bearingBetween(a, b) {
    const toRad = Math.PI / 180;
    const lat1 = a[0] * toRad, lat2 = b[0] * toRad;
    const dLng = (b[1] - a[1]) * toRad;
    const y = Math.sin(dLng) * Math.cos(lat2);
    const x = Math.cos(lat1) * Math.sin(lat2) - Math.sin(lat1) * Math.cos(lat2) * Math.cos(dLng);
    return (Math.atan2(y, x) / toRad + 360) % 360;
}

// Usa el rumbo del GPS si lo da; si no, lo calcula con el desplazamiento desde la última
// posición, solo si se ha movido al menos 8 m (parado, el GPS da direcciones al azar).
function updateHeading(latLng, bearing) {
    if (bearing != null && !isNaN(bearing)) {
        lastHeading = bearing;
        lastHeadingFrom = latLng;
    } else if (!lastHeadingFrom) {
        lastHeadingFrom = latLng;
    } else if (map.distance(lastHeadingFrom, latLng) >= 8) {
        lastHeading = bearingBetween(lastHeadingFrom, latLng);
        lastHeadingFrom = latLng;
    }

    const el = userMarker && userMarker.getElement();
    const pin = el && el.querySelector('.user-heading');
    const dot = el && el.querySelector('.user-dot');
    if (!pin || !dot) return;
    // Sin dirección: punto redondo. Con dirección: flecha con la punta hacia donde va.
    if (lastHeading == null) {
        pin.style.display = 'none';
        dot.style.display = 'block';
    } else {
        dot.style.display = 'none';
        pin.style.display = 'block';
        pin.style.transform = 'rotate(' + lastHeading + 'deg)';
    }
}

// Función llamada desde Android con la ubicación GPS.
// bearing: dirección de avance en grados que da el GPS (null si no la sabe, p. ej. parado).
window.updateUserLocation = function(latitude, longitude, accuracy = 10, shouldFly = true, bearing = null) {
    if (latitude == null || longitude == null) return;

    const latLng = [latitude, longitude];

    if (!userMarker) {
        // Flecha afilada con cola en V que apunta hacia donde va el usuario.
        // Color en style.css: lila con el mapa claro, dorado con el oscuro.
        // La posición GPS es (22, 24) dentro del icono de 44x44: ahí gira la flecha.
        const customIcon = L.divIcon({
            className: 'user-marker-container',
            html: '<div class="user-location">' +
                '<svg class="user-heading" viewBox="0 0 44 44" width="44" height="44">' +
                '<path class="user-shape" d="M22 3 L34 37 L22 29 L10 37 Z" ' +
                'stroke="#FFFFFF" stroke-width="2.5" stroke-linejoin="miter" stroke-miterlimit="10"/>' +
                '</svg>' +
                '<div class="user-dot"></div>' +
                '</div>',
            iconSize: [44, 44],
            iconAnchor: [22, 24]
        });
        userMarker = L.marker(latLng, { icon: customIcon }).addTo(map)
            .bindPopup('<strong>Tu ubicación (GPS)</strong>');

        map.setView(latLng, 16);
    } else {
        userMarker.setLatLng(latLng);
        if (followUser) {
            // Seguimiento activo (grabando): la cámara va detrás del usuario.
            panToUser(latLng);
        } else if (shouldFly) {
            map.panTo(latLng);
        }
    }

    updateHeading(latLng, bearing);

    // Actualizar círculo de precisión
    if (accuracyCircle) {
        map.removeLayer(accuracyCircle);
    }
    accuracyCircle = L.circle(latLng, {
        radius: accuracy,
        color: '#A22FFF',
        weight: 1.5,
        fillColor: '#A22FFF',
        fillOpacity: 0.15
    }).addTo(map);
};

// --- Seguimiento de la ubicación durante la grabación ---
// Con followUser activo, cada posición nueva mueve el mapa para que el usuario siga a la vista.
// Si el usuario arrastra el mapa con el dedo, el seguimiento se desactiva y se avisa a Android
// (que muestra el botón de centrar). followBottomInset: alto en px CSS que tapa el panel
// inferior de la pantalla; el usuario se coloca en el centro de la parte visible del mapa.
let followUser = false;
let followBottomInset = 0;

function panToUser(latLng, animate = true) {
    const point = map.project(latLng, map.getZoom()).add([0, followBottomInset / 2]);
    map.panTo(map.unproject(point, map.getZoom()), { animate: animate });
}

window.setFollowUser = function(enabled, bottomInset = 0) {
    followUser = !!enabled;
    followBottomInset = bottomInset || 0;
    if (followUser && userMarker) {
        panToUser(userMarker.getLatLng(), false);
    }
};

// 'dragstart' solo salta cuando es el usuario quien arrastra (no con panTo/setView).
map.on('dragstart', () => {
    if (!followUser) return;
    followUser = false;
    if (window.AndroidBridge && typeof window.AndroidBridge.onUserMovedMap === 'function') {
        window.AndroidBridge.onUserMovedMap();
    }
});

// Centrar en el usuario
window.centerOnUser = function() {
    if (userMarker) {
        map.setView(userMarker.getLatLng(), 16);
    }
};

// Dibuja o actualiza la geometría de la ruta (LineString GeoJSON [lng, lat] -> Leaflet [lat, lng])
window.setRouteGeometry = function(geoJsonFeature) {
    if (routePolyline) {
        map.removeLayer(routePolyline);
        routePolyline = null;
    }

    if (!geoJsonFeature || !geoJsonFeature.geometry || !geoJsonFeature.geometry.coordinates) {
        return;
    }

    // GeoJSON usa [lng, lat], Leaflet polyline espera [lat, lng]
    const latLngs = geoJsonFeature.geometry.coordinates.map(coord => [coord[1], coord[0]]);

    routePolyline = L.polyline(latLngs, {
        color: '#A22FFF',
        weight: 5,
        opacity: 0.85,
        lineJoin: 'round'
    }).addTo(map);

    // Ajustar vista a la ruta
    map.fitBounds(routePolyline.getBounds(), { padding: [50, 50], maxZoom: 16 });
};

// Dibuja la ruta marcada para realizar (RouteDetail / markedRoute con [lat, lng])
window.showRoute = function(latLngs, color = '#7C3AED') {
    if (markedRoutePolyline) {
        map.removeLayer(markedRoutePolyline);
        markedRoutePolyline = null;
    }
    if (!latLngs || !Array.isArray(latLngs) || latLngs.length === 0) return;

    markedRoutePolyline = L.polyline(latLngs, {
        color: color,
        weight: 5,
        opacity: 0.85,
        lineJoin: 'round'
    }).addTo(map);

    map.fitBounds(markedRoutePolyline.getBounds(), { padding: [50, 50], maxZoom: 16 });
};

window.clearMarkedRoute = function() {
    if (markedRoutePolyline) {
        map.removeLayer(markedRoutePolyline);
        markedRoutePolyline = null;
    }
    window.clearRouteFollow();
};

// --- Seguimiento de ruta (RouteFollower) ---
// Camino a pie hasta la ruta, discontinuo, cuando el usuario todavía no está en ella.
let approachPolyline = null;

// remaining: lo que falta de la ruta [[lat, lng], ...]; lo recorrido deja de dibujarse.
// approach: camino hasta la ruta [[lat, lng], ...], o vacío si ya va por ella.
// No mueve la vista: la sigue el usuario.
window.updateRouteFollow = function(remaining, approach, color = '#7C3AED') {
    if (!Array.isArray(remaining) || remaining.length < 2) {
        if (markedRoutePolyline) {
            map.removeLayer(markedRoutePolyline);
            markedRoutePolyline = null;
        }
    } else if (markedRoutePolyline) {
        markedRoutePolyline.setLatLngs(remaining);
    } else {
        markedRoutePolyline = L.polyline(remaining, {
            color: color,
            weight: 5,
            opacity: 0.85,
            lineJoin: 'round'
        }).addTo(map);
    }

    if (!Array.isArray(approach) || approach.length < 2) {
        window.clearRouteFollow();
    } else if (approachPolyline) {
        approachPolyline.setLatLngs(approach);
    } else {
        approachPolyline = L.polyline(approach, {
            color: color,
            weight: 4,
            opacity: 0.9,
            dashArray: '8 10',
            lineJoin: 'round'
        }).addTo(map);
    }
};

window.clearRouteFollow = function() {
    if (approachPolyline) {
        map.removeLayer(approachPolyline);
        approachPolyline = null;
    }
};

// Muestra marcadores para los waypoints
window.setWaypoints = function(waypoints) {
    waypointMarkers.forEach(m => map.removeLayer(m));
    waypointMarkers = [];

    if (!waypoints || !Array.isArray(waypoints)) return;

    waypoints.forEach((wp, index) => {
        // wp es [lng, lat] (GeoJSON)
        const lat = wp[1];
        const lng = wp.length > 1 ? wp[0] : 0;

        const wpIcon = L.divIcon({
            className: 'waypoint-marker',
            html: '<div style="width:18px;height:18px;border-radius:50%;background-color:#FFFFFF;border:3px solid #A22FFF;box-shadow:0 0 6px rgba(0,0,0,0.3);"></div>',
            iconSize: [18, 18],
            iconAnchor: [9, 9]
        });

        const marker = L.marker([lat, lng], {
            icon: wpIcon,
            draggable: waypointSelectionEnabled
        }).addTo(map);

        const popupContainer = document.createElement('div');
        popupContainer.className = 'waypoint-popup';

        const title = document.createElement('strong');
        title.textContent = `Punto ${index + 1}`;
        popupContainer.appendChild(title);

        if (waypointSelectionEnabled) {
            const removeBtn = document.createElement('button');
            removeBtn.type = 'button';
            removeBtn.className = 'waypoint-remove-btn';
            removeBtn.textContent = 'Quitar punto';
            removeBtn.addEventListener('click', (ev) => {
                L.DomEvent.stopPropagation(ev);
                map.closePopup();
                if (window.AndroidBridge && typeof window.AndroidBridge.onWaypointRemoved === 'function') {
                    window.AndroidBridge.onWaypointRemoved(index);
                }
            });
            popupContainer.appendChild(removeBtn);

            marker.on('dragend', (event) => {
                const pos = event.target.getLatLng();
                if (window.AndroidBridge && typeof window.AndroidBridge.onWaypointMoved === 'function') {
                    window.AndroidBridge.onWaypointMoved(index, pos.lat, pos.lng);
                }
            });
        }

        marker.bindPopup(popupContainer);
        waypointMarkers.push(marker);
    });
};

// Limpia ruta y waypoints
window.clearRoute = function() {
    window.setRouteGeometry(null);
    window.setWaypoints([]);
    window.clearMarkedRoute();
};

// Captura de clics en el mapa para añadir waypoints
map.on('click', (e) => {
    if (!waypointSelectionEnabled) return;
    const lat = e.latlng.lat;
    const lng = e.latlng.lng;
    if (window.AndroidBridge && typeof window.AndroidBridge.onMapClicked === 'function') {
        window.AndroidBridge.onMapClicked(lat, lng);
    }
});
