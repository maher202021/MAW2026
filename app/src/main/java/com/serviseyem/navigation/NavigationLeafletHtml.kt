package com.serviseyem.navigation

import org.json.JSONObject

internal fun buildNavigationLeafletHtml(
    startLat: Double,
    startLon: Double,
    endLat: Double,
    endLon: Double,
    destName: String,
    preferOsmOffline: Boolean = false
): String {
    val primaryTileUrl = "https://services.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/{z}/{y}/{x}"
    val subdomainsValue = "abc"
    val safeDestJson = JSONObject.quote(destName)
    val keepBufferValue = if (preferOsmOffline) 6 else 4
    return """
    <!DOCTYPE html>
    <html lang="ar" dir="rtl">
    <head>
        <meta charset="utf-8" />
        <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
        <link rel="stylesheet" href="https://openstreetmap.org/__assets__/leaflet.css" />
        <script src="https://openstreetmap.org/__assets__/leaflet.js"></script>
        <script src="https://openstreetmap.org/__assets__/yemen_vector_basemap.js"></script>
        <style>
            html, body, #map { width: 100%; height: 100%; margin: 0; padding: 0; background: #1E4D7B; overflow: hidden; }
            #map, .leaflet-tile-pane, .leaflet-tile {
                will-change: transform;
                backface-visibility: hidden;
                -webkit-backface-visibility: hidden;
            }
            #map.is-gesturing {
                transition: none !important;
            }
            #map.no-tiles {
                background: #0B1220;
                background-image:
                    linear-gradient(rgba(0,229,255,.05) 1px, transparent 1px),
                    linear-gradient(90deg, rgba(0,229,255,.05) 1px, transparent 1px);
                background-size: 54px 54px;
            }
            #map:not(.nav-night):not(.nav-sat) .leaflet-tile-pane {
                filter: contrast(110%) saturate(115%) brightness(102%);
            }
            #map.nav-night .leaflet-tile-pane {
                filter: invert(92%) hue-rotate(180deg) brightness(88%) contrast(110%) saturate(85%);
            }
            #nav-horizon-fade {
                display: none;
                position: fixed;
                top: 0; left: 0; right: 0;
                height: 150px;
                background: linear-gradient(180deg, rgba(11, 18, 32, 0.94) 0%, rgba(11, 18, 32, 0.65) 55%, rgba(11, 18, 32, 0) 100%);
                pointer-events: none;
                z-index: 410;
            }
            #offline-tiles-banner {
                display: none;
                position: fixed;
                bottom: 92px;
                left: 50%;
                transform: translateX(-50%);
                z-index: 900;
                background: rgba(11, 18, 32, 0.95);
                color: #FCD34D;
                border: 1px solid rgba(252, 211, 77, 0.55);
                border-radius: 999px;
                padding: 6px 16px;
                font-size: 11px;
                font-family: sans-serif;
                font-weight: 700;
                white-space: nowrap;
                box-shadow: 0 4px 14px rgba(0,0,0,0.6);
            }
            #osm-attribution {
                position: fixed;
                bottom: 8px;
                right: 8px;
                z-index: 900;
                background: rgba(11, 18, 32, 0.82);
                color: #94A3B8;
                border-radius: 8px;
                padding: 2px 7px;
                font-size: 9px;
                font-family: sans-serif;
                pointer-events: none;
            }
            @keyframes navRouteFlow {
                0% { stroke-dashoffset: 48; }
                100% { stroke-dashoffset: 0; }
            }
            .nav-animated-flow {
                animation: navRouteFlow 1.1s linear infinite;
            }
            .nav-route-chevron {
                width: 22px;
                height: 22px;
                display: flex;
                align-items: center;
                justify-content: center;
                pointer-events: none;
                filter: drop-shadow(0 2px 4px rgba(0, 0, 0, 0.85));
            }
            .nav-maneuver-pill {
                display: inline-flex;
                align-items: center;
                gap: 5px;
                padding: 4px 10px;
                border-radius: 999px;
                background: rgba(6, 78, 59, 0.96);
                border: 1.8px solid #34D399;
                color: #ECFDF5;
                font-size: 11px;
                font-weight: 800;
                font-family: sans-serif;
                white-space: nowrap;
                max-width: 180px;
                overflow: hidden;
                text-overflow: ellipsis;
                box-shadow: 0 4px 14px rgba(0, 0, 0, 0.65);
                direction: rtl;
                cursor: pointer;
            }
            .nav-street-shield {
                display: inline-flex;
                align-items: center;
                gap: 4px;
                padding: 3px 9px;
                border-radius: 8px;
                background: rgba(15, 23, 42, 0.94);
                border: 1.5px solid #38BDF8;
                color: #F8FAFC;
                font-size: 11px;
                font-weight: 800;
                font-family: sans-serif;
                white-space: nowrap;
                box-shadow: 0 4px 12px rgba(0, 0, 0, 0.65);
                direction: rtl;
                cursor: pointer;
                transition: transform 0.15s ease;
            }
            .nav-street-shield:hover {
                transform: scale(1.08);
            }
            @keyframes navSonarPulse {
                0% { transform: scale(0.65); opacity: 0.95; }
                50% { transform: scale(1.25); opacity: 0.45; }
                100% { transform: scale(1.85); opacity: 0; }
            }
            .nav-sonar-ring {
                position: absolute;
                top: 50%; left: 50%;
                width: 44px; height: 44px;
                margin: -22px 0 0 -22px;
                border-radius: 50%;
                border: 2px solid #00E5FF;
                animation: navSonarPulse 1.8s ease-out infinite;
                pointer-events: none;
            }
            .user-nav-avatar {
                width: 56px; height: 56px;
                display: flex; align-items: center; justify-content: center;
                position: relative;
                pointer-events: none;
                transition: transform 0.22s cubic-bezier(0.2, 0, 0, 1);
            }
            .dest-pulse {
                width: 28px; height: 28px;
                background: #EF4444;
                border: 3.5px solid #ffffff;
                border-radius: 50%;
                box-shadow: 0 0 22px #EF4444;
            }
            .corridor-poi-pill {
                display: inline-flex;
                align-items: center;
                gap: 4px;
                padding: 3px 8px;
                border-radius: 999px;
                background: rgba(11, 18, 32, 0.94);
                color: #F8FAFC;
                font-size: 11px;
                font-weight: 700;
                font-family: sans-serif;
                white-space: nowrap;
                box-shadow: 0 2px 10px rgba(0, 0, 0, 0.6);
                max-width: 160px;
                overflow: hidden;
                text-overflow: ellipsis;
                direction: rtl;
                cursor: pointer;
            }
            .corridor-poi-detailed-card {
                display: inline-flex;
                align-items: center;
                gap: 6px;
                padding: 4px 10px;
                border-radius: 12px;
                background: rgba(11, 18, 32, 0.96);
                color: #F8FAFC;
                font-family: sans-serif;
                box-shadow: 0 4px 16px rgba(0,0,0,0.7);
                white-space: nowrap;
                direction: rtl;
                cursor: pointer;
                border-width: 1.6px;
                border-style: solid;
                transition: transform 0.15s ease;
            }
            .corridor-poi-detailed-card:hover {
                transform: scale(1.06);
            }
            .corridor-poi-side-badge {
                font-size: 9.5px;
                padding: 1px 5px;
                border-radius: 6px;
                font-weight: 700;
                background: rgba(56, 189, 248, 0.22);
                color: #38BDF8;
            }
            .corridor-poi-dot {
                width: 24px;
                height: 24px;
                border-radius: 50%;
                background: rgba(11, 18, 32, 0.94);
                display: flex;
                align-items: center;
                justify-content: center;
                font-size: 13px;
                box-shadow: 0 2px 8px rgba(0, 0, 0, 0.6);
                cursor: pointer;
            }
            .corridor-tooltip {
                background: rgba(11, 18, 32, 0.95) !important;
                border: 1.5px solid rgba(56, 189, 248, 0.6) !important;
                color: #F8FAFC !important;
                border-radius: 10px !important;
                padding: 4px 8px !important;
                font-size: 11px !important;
                font-weight: 700 !important;
                font-family: sans-serif !important;
                box-shadow: 0 4px 12px rgba(0,0,0,0.6) !important;
            }
            .corridor-tooltip:before { display: none !important; }
            .leaflet-control-attribution { display: none !important; }
        </style>
    </head>
    <body>
        <div id="map"></div>
        <div id="nav-horizon-fade"></div>
        <div id="offline-tiles-banner">الخريطة تعتمد على المخابئ أو المسار المحلي</div>
        <div id="osm-attribution">© مساهمو OpenStreetMap</div>
        <script>
            // [نظام خرائط وملاحة عالمي - ملكنا]
            function escapeHtml(str) {
                if (str === null || str === undefined) return '';
                return String(str)
                    .replace(/&/g, '&amp;')
                    .replace(/</g, '&lt;')
                    .replace(/>/g, '&gt;')
                    .replace(/"/g, '&quot;')
                    .replace(/'/g, '&#39;');
            }
            function safeHex(c, fallback) {
                return /^#[0-9A-Fa-f]{3,8}$/.test(c || '') ? c : (fallback || '#00E5FF');
            }
            function isValidGps(lat, lng) {
                return isFinite(lat) && isFinite(lng) && !(lat === 0 && lng === 0) && lat >= -90 && lat <= 90 && lng >= -180 && lng <= 180;
            }
            var initStartValid = isValidGps($startLat, $startLon);
            var initCenter = initStartValid ? [$startLat, $startLon] : [$endLat, $endLon];

            var map = L.map('map', {
                center: initCenter,
                zoom: initStartValid ? 15 : 14,
                minZoom: 0,
                maxZoom: 22,
                zoomControl: false,
                zoomSnap: 1,
                zoomDelta: 1,
                preferCanvas: true,
                fadeAnimation: false,
                markerZoomAnimation: false
            });
            var navSvgRenderer = L.svg({ padding: 0.5 });

            var TRANSPARENT_TILE = 'data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7';
            var osmLayer = L.tileLayer('$primaryTileUrl', {
                maxNativeZoom: 19,
                maxZoom: 22,
                subdomains: '$subdomainsValue',
                updateWhenIdle: true,
                updateWhenZooming: false,
                keepBuffer: $keepBufferValue,
                detectRetina: false,
                crossOrigin: false,
                errorTileUrl: TRANSPARENT_TILE
            });
            var satLayer = L.tileLayer(
                'https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}',
                { maxNativeZoom: 19, maxZoom: 22, updateWhenIdle: true, updateWhenZooming: false, keepBuffer: 4, errorTileUrl: TRANSPARENT_TILE }
            );
            var satRoadsLabels = L.tileLayer(
                'https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Transportation/MapServer/tile/{z}/{y}/{x}',
                { maxNativeZoom: 19, maxZoom: 22, opacity: 0.92, zIndex: 450, errorTileUrl: TRANSPARENT_TILE }
            );
            var satPlacesLabels = L.tileLayer(
                'https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/{z}/{y}/{x}',
                { maxNativeZoom: 19, maxZoom: 22, opacity: 0.96, zIndex: 451, errorTileUrl: TRANSPARENT_TILE }
            );
            var baseLayer = osmLayer.addTo(map);
            var currentNavStyle = 'osm_streets';

            var tileErrCount = 0;
            var notifiedTilesLoaded = false;
            var hasNavRasterTiles = false;
            var navVectorLayer = (typeof window.YemenVectorBasemap !== 'undefined')
                ? window.YemenVectorBasemap.attach(map, {
                    getIs3D: function() { return is3DMode && !pickMode; },
                    getHasRasterTiles: function() { return hasNavRasterTiles; },
                    getIsNightMode: function() { return currentNavStyle === 'night'; }
                })
                : null;
            function notifyNavTiles(failing) {
                hasNavRasterTiles = !failing && notifiedTilesLoaded;
                var el = document.getElementById('map');
                var b = document.getElementById('offline-tiles-banner');
                if (el) el.classList.toggle('no-tiles', failing);
                if (b) b.style.display = failing ? 'block' : 'none';
                if (navVectorLayer) navVectorLayer.redraw();
            }
            function bindTileEvents(layer, fallbackTemplate) {
                if (!layer || layer._navEventsBound) return;
                layer._navEventsBound = true;
                layer.on('tileerror', function(err) {
                    var tile = err && err.tile;
                    var coords = err && err.coords;
                    if (fallbackTemplate && tile && coords && !tile._hasMirrorFallback) {
                        tile._hasMirrorFallback = true;
                        tile.src = fallbackTemplate
                            .replace('{z}', coords.z)
                            .replace('{x}', coords.x)
                            .replace('{y}', coords.y);
                        return;
                    }
                    tileErrCount++;
                    if (tileErrCount >= 6) {
                        notifyNavTiles(true);
                        if (window.NavBridge && window.NavBridge.onTilesFailed) {
                            window.NavBridge.onTilesFailed();
                        }
                    }
                });
                layer.on('tileload', function() {
                    tileErrCount = 0;
                    notifiedTilesLoaded = true;
                    hasNavRasterTiles = true;
                    notifyNavTiles(false);
                    if (window.NavBridge && window.NavBridge.onTilesLoaded) {
                        window.NavBridge.onTilesLoaded();
                    }
                });
            }
            bindTileEvents(osmLayer, 'https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/{z}/{y}/{x}');
            bindTileEvents(satLayer, 'https://tiles.maps.eox.at/wmts/1.0.0/s2cloudless-2023_3857/default/GoogleMapsCompatible/{z}/{y}/{x}.jpg');

            window.setNavMapStyle = function(styleKey) {
                currentNavStyle = styleKey || 'osm_streets';
                var el = document.getElementById('map');
                var attrEl = document.getElementById('osm-attribution');
                [osmLayer, satLayer, satRoadsLabels, satPlacesLabels].forEach(function(l) {
                    if (map.hasLayer(l)) map.removeLayer(l);
                });
                if (el) {
                    el.classList.toggle('nav-night', currentNavStyle === 'night');
                    el.classList.toggle('nav-sat', currentNavStyle === 'satellite_hybrid');
                }
                tileErrCount = 0;
                hasNavRasterTiles = false;
                if (currentNavStyle === 'satellite_hybrid') {
                    satLayer.addTo(map);
                    satRoadsLabels.addTo(map);
                    satPlacesLabels.addTo(map);
                    if (attrEl) attrEl.textContent = '© Esri World Imagery & Places';
                } else {
                    osmLayer.addTo(map);
                    if (attrEl) attrEl.textContent = '© مساهمو OpenStreetMap';
                }
                if (navVectorLayer) navVectorLayer.redraw();
            };

            function makeUserHtml(deg) {
                var rot = isFinite(deg) ? deg : 0;
                return '<div class="user-nav-avatar" style="transform:rotate(' + rot + 'deg);">' +
                    '<div class="nav-sonar-ring"></div>' +
                    '<svg width="56" height="56" viewBox="0 0 56 56">' +
                    '<defs>' +
                      '<linearGradient id="headlightBeam" x1="0" y1="1" x2="0" y2="0">' +
                        '<stop offset="0%" stop-color="#00E5FF" stop-opacity="0"/>' +
                        '<stop offset="40%" stop-color="#38BDF8" stop-opacity="0.25"/>' +
                        '<stop offset="100%" stop-color="#FFFFFF" stop-opacity="0.65"/>' +
                      '</linearGradient>' +
                      '<linearGradient id="arrowLeftFacet" x1="0" y1="0" x2="1" y2="1">' +
                        '<stop offset="0%" stop-color="#38BDF8"/>' +
                        '<stop offset="60%" stop-color="#0284C7"/>' +
                        '<stop offset="100%" stop-color="#0369A1"/>' +
                      '</linearGradient>' +
                      '<linearGradient id="arrowRightFacet" x1="1" y1="0" x2="0" y2="1">' +
                        '<stop offset="0%" stop-color="#00E5FF"/>' +
                        '<stop offset="60%" stop-color="#0284C7"/>' +
                        '<stop offset="100%" stop-color="#075985"/>' +
                      '</linearGradient>' +
                      '<filter id="vehicleDropShadow" x="-30%" y="-30%" width="160%" height="160%">' +
                        '<feDropShadow dx="0" dy="4" stdDeviation="4" flood-color="#000000" flood-opacity="0.65"/>' +
                      '</filter>' +
                    '</defs>' +
                    '<path d="M28 26 L12 2 L44 2 Z" fill="url(#headlightBeam)"/>' +
                    '<circle cx="28" cy="30" r="16" fill="rgba(15, 23, 42, 0.75)" stroke="#00E5FF" stroke-width="1.8"/>' +
                    '<circle cx="28" cy="30" r="13" fill="rgba(2, 132, 199, 0.35)"/>' +
                    '<g filter="url(#vehicleDropShadow)">' +
                      '<path d="M28 11 L15 41 L28 34 Z" fill="url(#arrowLeftFacet)"/>' +
                      '<path d="M28 11 L41 41 L28 34 Z" fill="url(#arrowRightFacet)"/>' +
                      '<line x1="28" y1="11" x2="28" y2="34" stroke="#FFFFFF" stroke-width="1.5" stroke-linecap="round"/>' +
                      '<circle cx="28" cy="11" r="1.5" fill="#FFFFFF"/>' +
                    '</g>' +
                    '</svg>' +
                    '</div>';
            }
            var userIcon = L.divIcon({ className: '', html: makeUserHtml(0), iconSize: [56, 56], iconAnchor: [28, 28] });
            var destIcon = L.divIcon({ className: 'dest-pulse', iconSize: [28, 28], iconAnchor: [14, 14] });

            var userMarker = initStartValid ? L.marker([$startLat, $startLon], { icon: userIcon, zIndexOffset: 2000 }).addTo(map) : null;
            var destMarker = L.marker([$endLat, $endLon], { icon: destIcon, zIndexOffset: 1900 }).addTo(map).bindPopup('');
            destMarker.getPopup().setContent(escapeHtml($safeDestJson));

            var routeShadow = null;
            var routeCasing = null;
            var routePolyline = null;
            var routeFlow = null;
            var routeArrowsLayer = L.layerGroup().addTo(map);
            var maneuversLayerGroup = L.layerGroup().addTo(map);
            var streetNamesLayerGroup = L.layerGroup().addTo(map);
            var pickMode = false;
            var is3DMode = true;
            var isFollowingUser = true;
            var isProgrammaticMove = false;

            function distMeters(a, b) {
                var R = 6371000;
                var dLat = (b[0] - a[0]) * Math.PI / 180;
                var dLon = (b[1] - a[1]) * Math.PI / 180;
                var lat1 = a[0] * Math.PI / 180;
                var lat2 = b[0] * Math.PI / 180;
                var x = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                        Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
                return R * 2 * Math.atan2(Math.sqrt(x), Math.sqrt(1 - x));
            }
            function calcBearingDeg(a, b) {
                var lat1 = a[0] * Math.PI / 180;
                var lat2 = b[0] * Math.PI / 180;
                var dLon = (b[1] - a[1]) * Math.PI / 180;
                var y = Math.sin(dLon) * Math.cos(lat2);
                var x = Math.cos(lat1) * Math.sin(lat2) - Math.sin(lat1) * Math.cos(lat2) * Math.cos(dLon);
                return (Math.atan2(y, x) * 180 / Math.PI + 360) % 360;
            }

            function syncMapTransform() {
                var mapEl = document.getElementById('map');
                var fadeEl = document.getElementById('nav-horizon-fade');
                if (!mapEl) return;
                if (is3DMode && !pickMode) {
                    mapEl.style.perspective = '820px';
                    mapEl.style.transform = 'perspective(820px) rotateX(48deg) scale(1.30)';
                    mapEl.style.transformOrigin = 'center 76%';
                    if (!mapEl.classList.contains('is-gesturing')) {
                        mapEl.style.transition = 'transform 0.4s cubic-bezier(0.2, 0, 0, 1)';
                    }
                    if (fadeEl) fadeEl.style.display = 'block';
                } else {
                    mapEl.style.perspective = 'none';
                    mapEl.style.transform = 'none';
                    if (!mapEl.classList.contains('is-gesturing')) {
                        mapEl.style.transition = 'transform 0.35s ease';
                    }
                    if (fadeEl) fadeEl.style.display = 'none';
                }
                if (navVectorLayer) navVectorLayer.redraw();
            }

            function setFollowingState(following) {
                if (isFollowingUser !== following) {
                    isFollowingUser = following;
                    if (window.NavBridge && window.NavBridge.onFollowStateChanged) {
                        window.NavBridge.onFollowStateChanged(!!isFollowingUser);
                    }
                }
            }

            map.on('dragstart zoomstart', function() {
                var mapEl = document.getElementById('map');
                if (mapEl) mapEl.classList.add('is-gesturing');
                if (!isProgrammaticMove) {
                    setFollowingState(false);
                }
            });
            map.on('dragend zoomend', function() {
                var mapEl = document.getElementById('map');
                if (mapEl) mapEl.classList.remove('is-gesturing');
                syncMapTransform();
            });

            window.setPickMode = function(on) {
                pickMode = !!on;
                var el = document.getElementById('map');
                if (el) el.style.cursor = on ? 'crosshair' : '';
                syncMapTransform();
            };

            map.on('click', function(e) {
                if (!pickMode) return;
                if (window.NavBridge && window.NavBridge.onNavMapPicked) {
                    window.NavBridge.onNavMapPicked(e.latlng.lat, e.latlng.lng);
                }
            });

            window.renderNavigationRouteSafe = function(args) {
                window.renderNavigationRoute(args.sLat, args.sLng, args.eLat, args.eLng, args.coords || [], args.title || '');
            };

            window.renderNavigationRoute = function(sLat, sLng, eLat, eLng, coords, title) {
                if (isValidGps(sLat, sLng)) {
                    if (!userMarker) {
                        userMarker = L.marker([sLat, sLng], { icon: userIcon, zIndexOffset: 2000 }).addTo(map);
                    } else {
                        userMarker.setLatLng([sLat, sLng]);
                    }
                }
                if (isValidGps(eLat, eLng)) {
                    destMarker.setLatLng([eLat, eLng]);
                }
                destMarker.setPopupContent('<b>🏁 ' + escapeHtml(String(title || 'الوجهة')) + '</b>');

                if (routeShadow) { map.removeLayer(routeShadow); routeShadow = null; }
                if (routeCasing) { map.removeLayer(routeCasing); routeCasing = null; }
                if (routePolyline) { map.removeLayer(routePolyline); routePolyline = null; }
                if (routeFlow) { map.removeLayer(routeFlow); routeFlow = null; }
                routeArrowsLayer.clearLayers();
                maneuversLayerGroup.clearLayers();

                var latlngs = [];
                for (var i = 0; i < coords.length; i++) {
                    if (isValidGps(coords[i][0], coords[i][1])) {
                        latlngs.push([coords[i][0], coords[i][1]]);
                    }
                }

                isProgrammaticMove = true;
                try {
                    if (latlngs.length > 0) {
                        routeShadow = L.polyline(latlngs, {
                            color: '#020617',
                            weight: 18,
                            opacity: 0.45,
                            lineJoin: 'round',
                            lineCap: 'round'
                        }).addTo(map);
                        routeCasing = L.polyline(latlngs, {
                            color: '#1E3A8A',
                            weight: 13,
                            opacity: 0.92,
                            lineJoin: 'round',
                            lineCap: 'round'
                        }).addTo(map);
                        routePolyline = L.polyline(latlngs, {
                            color: '#00E5FF',
                            weight: 7,
                            opacity: 0.98,
                            lineJoin: 'round',
                            lineCap: 'round'
                        }).addTo(map);
                        routeFlow = L.polyline(latlngs, {
                            color: '#FFFFFF',
                            weight: 3.5,
                            opacity: 0.85,
                            dashArray: '10, 14',
                            lineCap: 'round',
                            className: 'nav-animated-flow',
                            renderer: navSvgRenderer
                        }).addTo(map);

                        // Directional route chevrons every ~140m along the route
                        var totalLen = 0;
                        for (var k = 1; k < latlngs.length; k++) {
                            totalLen += distMeters(latlngs[k - 1], latlngs[k]);
                        }
                        var stepSpacing = totalLen > 12000 ? 320 : 140;
                        var accum = 0;
                        var placedChevrons = 0;
                        for (var j = 1; j < latlngs.length && placedChevrons < 48; j++) {
                            var segLen = distMeters(latlngs[j - 1], latlngs[j]);
                            if (segLen < 1) continue;
                            accum += segLen;
                            if (accum >= stepSpacing) {
                                accum = 0;
                                var midLat = (latlngs[j - 1][0] + latlngs[j][0]) * 0.5;
                                var midLng = (latlngs[j - 1][1] + latlngs[j][1]) * 0.5;
                                if (distMeters(latlngs[0], [midLat, midLng]) < 45 ||
                                    distMeters(latlngs[latlngs.length - 1], [midLat, midLng]) < 45) {
                                    continue;
                                }
                                var brg = calcBearingDeg(latlngs[j - 1], latlngs[j]);
                                var chevronIcon = L.divIcon({
                                    className: '',
                                    html: '<div class="nav-route-chevron" style="transform:rotate(' + brg + 'deg)">' +
                                          '<svg width="18" height="18" viewBox="0 0 20 20">' +
                                          '<path d="M10 2 L17 15 L10 11.5 L3 15 Z" fill="#FFFFFF" stroke="#0B1220" stroke-width="1.6" stroke-linejoin="round"/>' +
                                          '</svg></div>',
                                    iconSize: [20, 20],
                                    iconAnchor: [10, 10]
                                });
                                routeArrowsLayer.addLayer(L.marker([midLat, midLng], {
                                    icon: chevronIcon,
                                    interactive: false,
                                    zIndexOffset: 900
                                }));
                                placedChevrons++;
                            }
                        }

                        map.fitBounds(routePolyline.getBounds(), { padding: [90, 90] });
                    } else if (isValidGps(eLat, eLng)) {
                        map.setView([eLat, eLng], 15, { animate: true });
                    }
                } finally {
                    setTimeout(function() { isProgrammaticMove = false; }, 500);
                }
            };

            function maneuverEmojiForType(type) {
                switch (type) {
                    case 'TURN_RIGHT':
                    case 'SLIGHT_RIGHT':
                    case 'SHARP_RIGHT':
                        return '↱';
                    case 'TURN_LEFT':
                    case 'SLIGHT_LEFT':
                    case 'SHARP_LEFT':
                        return '↰';
                    case 'ROUNDABOUT':
                        return '🔄';
                    case 'U_TURN':
                        return '⤴️';
                    case 'DESTINATION':
                        return '🏁';
                    default:
                        return '⬆️';
                }
            }

            window.renderNavigationManeuvers = function(stepsJson) {
                maneuversLayerGroup.clearLayers();
                streetNamesLayerGroup.clearLayers();
                var steps = (typeof stepsJson === 'string') ? JSON.parse(stepsJson) : stepsJson;
                if (!steps || !Array.isArray(steps)) return;
                var z = map.getZoom();

                for (var i = 0; i < steps.length; i++) {
                    var s = steps[i];
                    if (!isValidGps(s.lat, s.lng)) continue;
                    var iconGlyph = maneuverEmojiForType(s.type);
                    var label = s.street ? s.street : (s.text || '');
                    if (!label) continue;

                    // 1) Maneuver Pill on Map
                    var pillIcon = L.divIcon({
                        className: '',
                        html: '<div class="nav-maneuver-pill"><span>' + escapeHtml(iconGlyph) + '</span>' +
                              '<span style="overflow:hidden;text-overflow:ellipsis;">' + escapeHtml(label) + '</span></div>',
                        iconSize: [160, 26],
                        iconAnchor: [80, 13]
                    });
                    var mm = L.marker([s.lat, s.lng], {
                        icon: pillIcon,
                        interactive: true,
                        zIndexOffset: 1500
                    });
                    mm.bindPopup('<div style="direction:rtl;text-align:right;font-family:sans-serif;font-weight:800;font-size:13px;color:#0F172A;padding:4px;">' +
                        escapeHtml(iconGlyph + ' ' + (s.text || label)) + '</div>');
                    maneuversLayerGroup.addLayer(mm);

                    // 2) Street Name Shield when street name is present
                    if (s.street && s.street.length >= 3) {
                        var shieldIcon = L.divIcon({
                            className: '',
                            html: '<div class="nav-street-shield"><span>🛣️</span><span>' + escapeHtml(s.street) + '</span></div>',
                            iconSize: [140, 26],
                            iconAnchor: [70, 13]
                        });
                        var sm = L.marker([s.lat, s.lng], {
                            icon: shieldIcon,
                            interactive: true,
                            zIndexOffset: 1300
                        });
                        sm.bindPopup('<div style="direction:rtl;text-align:right;font-family:sans-serif;font-weight:800;font-size:13px;color:#0F172A;padding:4px;">' +
                            '🛣️ <b>' + escapeHtml(s.street) + '</b><br><span style="font-size:11px;color:#475569;font-weight:600;">مسار الرحلة يعبر من هذا الشارع</span></div>');
                        streetNamesLayerGroup.addLayer(sm);
                    }
                }
            };

            window.set3DNavigationMode = function(enabled) {
                is3DMode = !!enabled;
                syncMapTransform();
            };

            window.updateUserPosition = function(lat, lng, heading) {
                if (!isValidGps(lat, lng)) return;
                if (!userMarker) {
                    userMarker = L.marker([lat, lng], { icon: userIcon, zIndexOffset: 2000 }).addTo(map);
                } else {
                    userMarker.setLatLng([lat, lng]);
                }
                var avatar = userMarker.getElement() && userMarker.getElement().querySelector('.user-nav-avatar');
                if (avatar && isFinite(heading)) {
                    avatar.style.transform = 'rotate(' + heading + 'deg)';
                }
                if (isFollowingUser && isValidGps(lat, lng)) {
                    isProgrammaticMove = true;
                    map.panTo([lat, lng], { animate: true, duration: 0.35 });
                    setTimeout(function() { isProgrammaticMove = false; }, 400);
                }
            };

            var corridorLayerGroup = L.layerGroup().addTo(map);
            var corridorMarkerMap = {};
            var corridorPoisCache = [];

            function formatAlongBadge(m) {
                if (!isFinite(m) || m <= 0) return '';
                if (m < 1000) return (Math.round(m / 10) * 10) + 'م';
                return (m / 1000).toFixed(1) + 'كم';
            }

            window.renderCorridorPois = function(poisJson) {
                corridorLayerGroup.clearLayers();
                corridorMarkerMap = {};
                var list = (typeof poisJson === 'string') ? JSON.parse(poisJson) : poisJson;
                if (!list || !Array.isArray(list)) {
                    corridorPoisCache = [];
                    return;
                }
                corridorPoisCache = list;
                var z = map.getZoom();

                // Sort by alongMeters
                list.sort(function(a, b) { return (a.alongMeters || 0) - (b.alongMeters || 0); });

                for (var i = 0; i < list.length; i++) {
                    var p = list[i];
                    if (!isValidGps(p.lat, p.lng)) continue;
                    var borderCol = safeHex(p.color, '#38BDF8');
                    var isKeyLandmark = (p.category === 'ROUNDABOUT' || p.category === 'AREA');
                    var isUtility = (p.category === 'FUEL' || p.category === 'MEDICAL' || p.category === 'MOSQUE');

                    // Progressive Level of Detail (LOD) based on zoom:
                    // z < 14: show only major roundabouts & key areas
                    // z 14-15.5: show roundabouts, areas, fuel, hospitals, mosques
                    // z >= 16: show ALL places along the road with detailed cards and side badges!
                    if (z < 14 && !isKeyLandmark) continue;
                    if (z < 16 && !isKeyLandmark && !isUtility && (i % 2 !== 0)) continue;

                    var distStr = formatAlongBadge(p.alongMeters);
                    var sideLabel = p.sideAr ? p.sideAr : '';

                    var html;
                    var iconSize;
                    var iconAnchor;

                    if (z >= 16) {
                        // Rich Detailed Street Card for Zoom >= 16 (عند تكبير المسار تظهر الأماكن بكامل تفاصيلها)
                        html = '<div class="corridor-poi-detailed-card" style="border-color:' + borderCol + ';">' +
                               '<span style="font-size:15px;">' + escapeHtml(p.emoji || '📍') + '</span>' +
                               '<div style="display:flex;flex-direction:column;gap:1px;text-align:right;">' +
                                 '<span style="font-size:11.5px;font-weight:800;color:#FFFFFF;max-width:145px;overflow:hidden;text-overflow:ellipsis;">' + escapeHtml(p.name) + '</span>' +
                                 '<div style="display:flex;align-items:center;gap:4px;">' +
                                   (sideLabel ? '<span class="corridor-poi-side-badge">' + escapeHtml(sideLabel) + '</span>' : '') +
                                   (distStr ? '<span style="font-size:9.5px;color:#94A3B8;font-weight:600;">' + escapeHtml(distStr) + '</span>' : '') +
                                 '</div>' +
                               '</div>' +
                               '</div>';
                        iconSize = [165, 38];
                        iconAnchor = [82, 19];
                    } else if (z >= 14 || isKeyLandmark) {
                        // Compact Pill for Zoom 14-15
                        html = '<div class="corridor-poi-pill" style="border:1.6px solid ' + borderCol + ';">' +
                               '<span>' + escapeHtml(p.emoji || '📍') + '</span>' +
                               '<span style="overflow:hidden;text-overflow:ellipsis;">' + escapeHtml(p.name) + '</span>' +
                               '</div>';
                        iconSize = [130, 25];
                        iconAnchor = [65, 12];
                    } else {
                        // Dot for lower zoom
                        html = '<div class="corridor-poi-dot" style="border:2px solid ' + borderCol + ';">' +
                               escapeHtml(p.emoji || '📍') + '</div>';
                        iconSize = [24, 24];
                        iconAnchor = [12, 12];
                    }

                    var icon = L.divIcon({
                        className: '',
                        html: html,
                        iconSize: iconSize,
                        iconAnchor: iconAnchor
                    });
                    var marker = L.marker([p.lat, p.lng], {
                        icon: icon,
                        zIndexOffset: isKeyLandmark ? 1400 : 900
                    });

                    var popupHtml =
                        '<div style="direction:rtl;text-align:right;font-family:sans-serif;min-width:175px;padding:5px;">' +
                        '<div style="font-weight:900;font-size:14px;color:#0F172A;margin-bottom:3px;">' +
                        escapeHtml((p.emoji || '📍') + ' ' + p.name) + '</div>' +
                        '<div style="font-size:11.5px;color:#334155;margin-bottom:4px;font-weight:700;">' +
                        escapeHtml((p.categoryLabel || '') + (sideLabel ? ' • ' + sideLabel : '')) + '</div>' +
                        (distStr ? '<div style="font-size:11.5px;color:#0284C7;font-weight:800;">📍 على مسافة ' + escapeHtml(distStr) + ' على امتداد المسار</div>' : '') +
                        (p.subtitle ? '<div style="font-size:11px;color:#64748B;margin-top:4px;">' + escapeHtml(p.subtitle) + '</div>' : '') +
                        '</div>';
                    marker.bindPopup(popupHtml);
                    corridorLayerGroup.addLayer(marker);
                    if (p.id) corridorMarkerMap[p.id] = marker;
                }
            };

            map.on('zoomend', function() {
                var z = map.getZoom();
                if (corridorPoisCache && corridorPoisCache.length > 0) {
                    window.renderCorridorPois(corridorPoisCache);
                }
                if (streetNamesLayerGroup) {
                    if (z >= 13) {
                        if (!map.hasLayer(streetNamesLayerGroup)) map.addLayer(streetNamesLayerGroup);
                    } else {
                        if (map.hasLayer(streetNamesLayerGroup)) map.removeLayer(streetNamesLayerGroup);
                    }
                }
            });

            window.zoomIn = function() {
                isProgrammaticMove = true;
                map.zoomIn();
                setTimeout(function() { isProgrammaticMove = false; }, 400);
            };

            window.zoomOut = function() {
                isProgrammaticMove = true;
                map.zoomOut();
                setTimeout(function() { isProgrammaticMove = false; }, 400);
            };

            window.focusCorridorPoi = function(lat, lng, id) {
                if (!isValidGps(lat, lng)) return;
                setFollowingState(false);
                isProgrammaticMove = true;
                map.flyTo([lat, lng], Math.max(map.getZoom(), 16), { animate: true, duration: 0.7 });
                setTimeout(function() {
                    isProgrammaticMove = false;
                    if (id && corridorMarkerMap[id]) {
                        corridorMarkerMap[id].openPopup();
                    }
                }, 750);
            };

            var hazardMarkersLayer = L.layerGroup().addTo(map);
            window.renderRoadHazards = function(hazards) {
                hazardMarkersLayer.clearLayers();
                if (!hazards || !hazards.length) return;
                for (var i = 0; i < hazards.length; i++) {
                    var h = hazards[i];
                    if (!isValidGps(h.lat, h.lng)) continue;
                    var badgeIcon = L.divIcon({
                        className: '',
                        html: '<div style="background:rgba(15,23,42,0.92);border:2px solid #EF4444;border-radius:50%;width:32px;height:32px;display:flex;align-items:center;justify-content:center;box-shadow:0 0 10px rgba(239,68,68,0.6);font-size:16px;">' +
                              escapeHtml(h.icon || '⚠️') + '</div>',
                        iconSize: [32, 32],
                        iconAnchor: [16, 16]
                    });
                    var m = L.marker([h.lat, h.lng], { icon: badgeIcon });
                    m.bindPopup('<b>' + escapeHtml(h.title || 'تنبيه طريق') + '</b><br><small>' + escapeHtml(h.desc || '') + '</small>');
                    hazardMarkersLayer.addLayer(m);
                }
            };

            window.applySmartZoom = function(zoomLevel) {
                if (!isFinite(zoomLevel) || !isFollowingUser) return;
                var cur = map.getZoom();
                if (Math.abs(cur - zoomLevel) >= 1) {
                    isProgrammaticMove = true;
                    map.setZoom(zoomLevel, { animate: true });
                    setTimeout(function() { isProgrammaticMove = false; }, 450);
                }
            };

            window.centerOnUser = function(lat, lng) {
                if (!isValidGps(lat, lng)) return;
                if (!userMarker) {
                    userMarker = L.marker([lat, lng], { icon: userIcon, zIndexOffset: 2000 }).addTo(map);
                } else {
                    userMarker.setLatLng([lat, lng]);
                }
                setFollowingState(true);
                isProgrammaticMove = true;
                map.setView([lat, lng], 17, { animate: true });
                setTimeout(function() { isProgrammaticMove = false; }, 450);
            };

            window.centerOnDestination = function(lat, lng) {
                if (!isValidGps(lat, lng)) return;
                setFollowingState(false);
                isProgrammaticMove = true;
                map.setView([lat, lng], 15, { animate: true });
                setTimeout(function() { isProgrammaticMove = false; }, 450);
            };
        </script>
    </body>
    </html>
    """.trimIndent()
}
