const map = new maplibregl.Map({
    container: 'map',

    style: 'https://tiles.openfreemap.org/styles/liberty',

    center: [2.6502, 39.5696],

    zoom: 10
});

new maplibregl.Marker()
    .setLngLat([2.6502, 39.5696])
    .addTo(map);