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
    center: [2.6502, 39.5696], // Inicial: Palma de Mallorca
    zoom: 13
});

map.addControl(new maplibregl.NavigationControl(), 'top-right');

// Marcador para la posición del usuario en tiempo real
let userMarker = null;

// Función global llamada desde Android cuando el GPS emite una ubicación
window.updateUserLocation = function(latitude, longitude, accuracy) {
    const coords = [longitude, latitude];

    if (!userMarker) {
        userMarker = new maplibregl.Marker({ color: '#0077b6' })
            .setLngLat(coords)
            .setPopup(new maplibregl.Popup().setHTML('<strong>Tu ubicación (GPS)</strong>'))
            .addTo(map);

        map.flyTo({ center: coords, zoom: 16 });
    } else {
        userMarker.setLngLat(coords);
        map.panTo(coords);
    }
};
