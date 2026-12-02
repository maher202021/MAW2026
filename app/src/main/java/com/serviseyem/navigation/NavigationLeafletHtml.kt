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
    val primaryTileUrl = "https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
    val subdomainsValue = "abc"
    val safeDestJson = JSONObject.quote(destName)
    val keepBufferValue = if (preferOsmOffline) 6 else 4
    return """
    <!DOCTYPE html>
    <html lang="ar" dir="rtl">
    <head>
        <meta charset="utf-8" />
        <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
        <link rel="stylesheet" href="file:///android_asset/leaflet.css" />
        <script src="file:///android_asset/leaflet.js"></script>
        <style>
            html, body, #map { width: 100%; height: 100%; margin: 0; padding: 0; background: #14202E; overflow: hidden; }
            #map, .leaflet-tile-pane, .leaflet-tile {
                will-change: transform;
                backface-visibility: hidden;
                -webkit-backface-visibility: hidden;
            }
            #map.is-gesturing {
                transition: none !important;
            }
            #map.no-tiles {
                background: #14202E;
                background-image:
                    linear-gradient(rgba(255,255,255,.04) 1px, transparent 1px),
                    linear-gradient(90deg, rgba(255,255,255,.04) 1px, transparent 1px);
                background-size: 64px 64px;
            }
            #map:not(.nav-night):not(.nav-sat) .leaflet-tile-pane {
                filter: contrast(108%) saturate(112%) brightness(102%);
            }
            #map.nav-night .leaflet-tile-pane {
                filter: invert(92%) hue-rotate(180deg) brightness(90%) contrast(106%) saturate(85%);
            }
            #nav-horizon-fade {
                display: none;
                position: fixed;
                top: 0; left: 0; right: 0;
                height: 96px;
                background: linear-gradient(180deg, rgba(11, 18, 32, 0.56) 0%, rgba(11, 18, 32, 0) 100%);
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
                background: rgba(11, 18, 32, 0.94);
                color: #FCD34D;
                border: 1px solid rgba(252, 211, 77, 0.45);
                border-radius: 999px;
                padding: 6px 14px;
                font-size: 11px;
                font-family: sans-serif;
                white-space: nowrap;
            }
            #osm-attribution {
                position: fixed;
                bottom: 8px;
                right: 8px;
                z-index: 900;
                background: rgba(11, 18, 32, 0.82);
                color: #CBD5E1;
                border-radius: 8px;
                padding: 2px 7px;
                font-size: 9.5px;
                font-family: sans-serif;
                pointer-events: none;
            }
            @keyframes navRouteFlow {
                0% { stroke-dashoffset: 48; }
                100% { stroke-dashoffset: 0; }
            }
            .nav-animated-flow {
                animation: navRouteFlow 1.2s linear infinite;
            }
            .nav-route-chevron {
                width: 20px;
                height: 20px;
                display: flex;
                align-items: center;
                justify-content: center;
                pointer-events: none;
                filter: drop-shadow(0 1px 3px rgba(0, 0, 0, 0.78));
            }
            .nav-maneuver-pill {
                display: inline-flex;
                align-items: center;
                gap: 4px;
                padding: 3px 8px;
                border-radius: 999px;
                background: rgba(6, 78, 59, 0.94);
                border: 1.5px solid #34D399;
                color: #ECFDF5;
                font-size: 10.5px;
                font-weight: 800;
                font-family: sans-serif;
                white-space: nowrap;
                max-width: 165px;
                overflow: hidden;
                text-overflow: ellipsis;
                box-shadow: 0 4px 12px rgba(0, 0, 0, 0.55);
                direction: rtl;
            }
            .user-nav-arrow {
                width: 40px; height: 40px;
                display: flex; align-items: center; justify-content: center;
                transition: transform 0.22s ease;
                filter: drop-shadow(0 4px 8px rgba(0, 229, 255, 0.45));
            }
            .dest-pulse {
                width: 26px; height: 26px;
                background: #EF4444;
                border: 3px solid #ffffff;
                border-radius: 50%;
                box-shadow: 0 0 18px #EF4444;
            }
            .corridor-poi-pill {
                display: inline-flex;
                align-items: center;
                gap: 3px;
                padding: 2px 6px;
                border-radius: 999px;
                background: rgba(11, 18, 32, 0.92);
                color: #F8FAFC;
                font-size: 10.5px;
                font-weight: 700;
                font-family: sans-serif;
                white-space: nowrap;
                box-shadow: 0 2px 8px rgba(0, 0, 0, 0.55);
                max-width: 150px;
                overflow: hidden;
                text-overflow: ellipsis;
                direction: rtl;
            }
            .corridor-poi-dot {
                width: 24px;
                height: 24px;
                border-radius: 50%;
                background: rgba(11, 18, 32, 0.92);
                display: flex;
                align-items: center;
                justify-content: center;
                font-size: 13px;
                box-shadow: 0 2px 8px rgba(0, 0, 0, 0.55);
            }
            .corridor-tooltip {
                background: rgba(11, 18, 32, 0.92) !important;
                border: 1px solid rgba(56, 189, 248, 0.45) !important;
                color: #F8FAFC !important;
                border-radius: 8px !important;
                padding: 2px 6px !important;
                font-size: 10.5px !important;
                font-weight: 700 !important;
                font-family: sans-serif !important;
                box-shadow: 0 2px 6px rgba(0,0,0,0.45) !important;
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
                maxZoom: 19,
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
                { maxZoom: 19, updateWhenIdle: true, updateWhenZooming: false, keepBuffer: 4, errorTileUrl: TRANSPARENT_TILE }
            );
            var satRoadsLabels = L.tileLayer(
                'https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Transportation/MapServer/tile/{z}/{y}/{x}',
                { maxZoom: 19, opacity: 0.92, zIndex: 450, errorTileUrl: TRANSPARENT_TILE }
            );
            var satPlacesLabels = L.tileLayer(
                'https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/{z}/{y}/{x}',
                { maxZoom: 19, opacity: 0.96, zIndex: 451, errorTileUrl: TRANSPARENT_TILE }
            );
            var baseLayer = osmLayer.addTo(map);
            var currentNavStyle = 'osm_streets';

            var tileErrCount = 0;
            var notifiedTilesLoaded = false;
            function notifyNavTiles(failing) {
                var el = document.getElementById('map');
                var b = document.getElementById('offline-tiles-banner');
                if (el) el.classList.toggle('no-tiles', failing);
                if (b) b.style.display = failing ? 'block' : 'none';
            }
            function bindTileEvents(layer) {
                if (!layer || layer._navEventsBound) return;
                layer._navEventsBound = true;
                layer.on('tileerror', function() {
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
                    notifyNavTiles(false);
                    if (!notifiedTilesLoaded) {
                        notifiedTilesLoaded = true;
                        if (window.NavBridge && window.NavBridge.onTilesLoaded) {
                            window.NavBridge.onTilesLoaded();
                        }
                    }
                });
            }
            bindTileEvents(osmLayer);
            bindTileEvents(satLayer);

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
                if (currentNavStyle === 'satellite_hybrid') {
                    satLayer.addTo(map);
                    satRoadsLabels.addTo(map);
                    satPlacesLabels.addTo(map);
                    if (attrEl) attrEl.textContent = '© Esri World Imagery & Places';
                } else {
                    osmLayer.addTo(map);
                    if (attrEl) attrEl.textContent = '© مساهمو OpenStreetMap';
                }
            };

            function makeUserHtml(deg) {
                var rot = isFinite(deg) ? deg : 0;
                return '<div class="user-nav-arrow" style="transform:rotate(' + rot + 'deg)">' +
                    '<svg width="40" height="40" viewBox="0 0 40 40">' +
                    '<defs><linearGradient id="navConeGrad" x1="0" y1="0" x2="0" y2="1">' +
                    '<stop offset="0%" stop-color="#00E5FF" stop-opacity="0.45"/>' +
                    '<stop offset="100%" stop-color="#00E5FF" stop-opacity="0"/>' +
                    '</linearGradient></defs>' +
                    '<path d="M20 18 L6 1 L34 1 Z" fill="url(#navConeGrad)"/>' +
                    '<circle cx="20" cy="22" r="13" fill="rgba(29, 78, 216, 0.34)" stroke="rgba(0, 229, 255, 0.65)" stroke-width="1.5"/>' +
                    '<path d="M20 7 L30 31 L20 25 L10 31 Z" fill="#00E5FF" stroke="#FFFFFF" stroke-width="2.2" stroke-linejoin="round"/>' +
                    '<path d="M20 7 L20 25 L10 31 Z" fill="rgba(255,255,255,0.22)"/>' +
                    '</svg></div>';
            }
            var userIcon = L.divIcon({ className: '', html: makeUserHtml(0), iconSize: [40, 40], iconAnchor: [20, 20] });
            var destIcon = L.divIcon({ className: 'dest-pulse', iconSize: [26, 26], iconAnchor: [13, 13] });

            var userMarker = initStartValid ? L.marker([$startLat, $startLon], { icon: userIcon, zIndexOffset: 2000 }).addTo(map) : null;
            var destMarker = L.marker([$endLat, $endLon], { icon: destIcon, zIndexOffset: 1900 }).addTo(map).bindPopup('');
            destMarker.getPopup().setContent(escapeHtml($safeDestJson));

            var routeShadow = null;
            var routeCasing = null;
            var routePolyline = null;
            var routeFlow = null;
            var routeArrowsLayer = L.layerGroup().addTo(map);
            var maneuversLayerGroup = L.layerGroup().addTo(map);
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
                    mapEl.style.perspective = '1100px';
                    mapEl.style.transform = 'perspective(1100px) rotateX(26deg) scale(1.06)';
                    mapEl.style.transformOrigin = 'bottom center';
                    if (!mapEl.classList.contains('is-gesturing')) {
                        mapEl.style.transition = 'transform 0.35s ease';
                    }
                    if (fadeEl) fadeEl.style.display = 'block';
                } else {
                    mapEl.style.perspective = 'none';
                    mapEl.style.transform = 'none';
                    if (fadeEl) fadeEl.style.display = 'none';
                }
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
                var steps = (typeof stepsJson === 'string') ? JSON.parse(stepsJson) : stepsJson;
                if (!steps || !Array.isArray(steps)) return;
                for (var i = 0; i < steps.length; i++) {
                    var s = steps[i];
                    if (!isValidGps(s.lat, s.lng)) continue;
                    var iconGlyph = maneuverEmojiForType(s.type);
                    var label = s.street ? s.street : (s.text || '');
                    if (!label) continue;
                    var pillIcon = L.divIcon({
                        className: '',
                        html: '<div class="nav-maneuver-pill"><span>' + escapeHtml(iconGlyph) + '</span>' +
                              '<span style="overflow:hidden;text-overflow:ellipsis;">' + escapeHtml(label) + '</span></div>',
                        iconSize: [140, 24],
                        iconAnchor: [70, 12]
                    });
                    var mm = L.marker([s.lat, s.lng], {
                        icon: pillIcon,
                        interactive: true,
                        zIndexOffset: 1350
                    });
                    mm.bindPopup('<div style="direction:rtl;text-align:right;font-family:sans-serif;font-weight:700;font-size:12px;">' +
                        escapeHtml(iconGlyph + ' ' + (s.text || label)) + '</div>');
                    maneuversLayerGroup.addLayer(mm);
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
                var arrow = userMarker.getElement() && userMarker.getElement().querySelector('.user-nav-arrow');
                if (arrow && isFinite(heading)) {
                    arrow.style.transform = 'rotate(' + heading + 'deg)';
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
                for (var i = 0; i < list.length; i++) {
                    var p = list[i];
                    if (!isValidGps(p.lat, p.lng)) continue;
                    var borderCol = safeHex(p.color, '#38BDF8');
                    var isKeyLandmark = (p.category === 'ROUNDABOUT' || p.category === 'AREA');
                    var showLabelPill = isKeyLandmark || z >= 14;
                    var html = showLabelPill
                        ? '<div class="corridor-poi-pill" style="border:1.5px solid ' + borderCol + ';">' +
                          '<span>' + escapeHtml(p.emoji || '📍') + '</span>' +
                          '<span style="overflow:hidden;text-overflow:ellipsis;">' + escapeHtml(p.name) + '</span>' +
                          '</div>'
                        : '<div class="corridor-poi-dot" style="border:2px solid ' + borderCol + ';">' +
                          escapeHtml(p.emoji || '📍') + '</div>';

                    var icon = L.divIcon({
                        className: '',
                        html: html,
                        iconSize: showLabelPill ? [120, 24] : [24, 24],
                        iconAnchor: showLabelPill ? [60, 12] : [12, 12]
                    });
                    var marker = L.marker([p.lat, p.lng], {
                        icon: icon,
                        zIndexOffset: isKeyLandmark ? 1200 : 800
                    });
                    var distStr = formatAlongBadge(p.alongMeters);
                    var popupHtml =
                        '<div style="direction:rtl;text-align:right;font-family:sans-serif;min-width:150px;">' +
                        '<div style="font-weight:800;font-size:13px;color:#0F172A;margin-bottom:3px;">' +
                        escapeHtml((p.emoji || '📍') + ' ' + p.name) + '</div>' +
                        '<div style="font-size:11px;color:#475569;margin-bottom:4px;">' +
                        escapeHtml((p.categoryLabel || '') + (p.sideAr ? ' • ' + p.sideAr : '')) + '</div>' +
                        (distStr ? '<div style="font-size:11px;color:#0284C7;font-weight:700;">على مسافة ' + escapeHtml(distStr) + ' من الانطلاق</div>' : '') +
                        (p.subtitle ? '<div style="font-size:10.5px;color:#64748B;margin-top:2px;">' + escapeHtml(p.subtitle) + '</div>' : '') +
                        '</div>';
                    marker.bindPopup(popupHtml);
                    corridorLayerGroup.addLayer(marker);
                    if (p.id) corridorMarkerMap[p.id] = marker;
                }
            };

            map.on('zoomend', function() {
                if (corridorPoisCache && corridorPoisCache.length > 0) {
                    window.renderCorridorPois(corridorPoisCache);
                }
            });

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
