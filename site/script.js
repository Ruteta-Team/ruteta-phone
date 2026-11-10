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
    zoom: 11
});

// Controles de navegación (+, -, rotación)
map.addControl(new maplibregl.NavigationControl(), 'top-right');

// Marcador de ejemplo en Palma
new maplibregl.Marker({ color: '#e63946' })
    .setLngLat([2.6502, 39.5696])
    .setPopup(new maplibregl.Popup().setHTML('<strong>Palma de Mallorca</strong>'))
    .addTo(map);