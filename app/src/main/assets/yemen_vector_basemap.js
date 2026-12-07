(function(global) {
    'use strict';

    // شبكة الشوارع والحدائق والجولات الحقيقية لأهم المدن اليمنية للعرض السريع بلا إنترنت وبنمط 2D/3D
    var YEMEN_PARKS = [
        { name: 'حديقة السبعين الكبرى', lat: 15.3320, lng: 44.2020, wM: 750, hM: 550, water: false },
        { name: 'حديقة الثورة العامة', lat: 15.3850, lng: 44.2050, wM: 650, hM: 500, water: false },
        { name: 'ميدان التحرير', lat: 15.3565, lng: 44.2055, wM: 320, hM: 260, water: false },
        { name: 'ساحل أبين وخور مكسر', lat: 12.8050, lng: 45.0450, wM: 1250, hM: 420, water: true },
        { name: 'حديقة النصر العامة', lat: 12.8350, lng: 45.0250, wM: 600, hM: 450, water: false },
        { name: 'متنزه صيرة', lat: 12.7750, lng: 45.0400, wM: 500, hM: 400, water: true },
        { name: 'حديقة الشعب - تعز', lat: 13.5820, lng: 44.0150, wM: 520, hM: 400, water: false },
        { name: 'متنزه جبل صبر', lat: 13.5450, lng: 44.0280, wM: 850, hM: 500, water: false },
        { name: 'حديقة الشعب - الحديدة', lat: 14.8020, lng: 42.9600, wM: 600, hM: 450, water: false },
        { name: 'كورنيش الكثيب', lat: 14.8250, lng: 42.9400, wM: 1150, hM: 360, water: true },
        { name: 'منتجع مشورة - إب', lat: 13.9850, lng: 44.1350, wM: 750, hM: 500, water: false },
        { name: 'خور المكلا', lat: 14.5360, lng: 49.1280, wM: 920, hM: 310, water: true },
        { name: 'سد مأرب التاريخي', lat: 15.3950, lng: 45.2400, wM: 880, hM: 560, water: true },
        { name: 'حديقة السعادة - ذمار', lat: 14.5480, lng: 44.4080, wM: 520, hM: 400, water: false }
    ];

    var YEMEN_ROADS = [
        // صنعاء
        { name: 'شارع الستين الغربي', hw: true, pts: [[15.3950,44.1680],[15.3780,44.1680],[15.3480,44.1720],[15.3200,44.1750]] },
        { name: 'شارع الستين الشرقي', hw: true, pts: [[15.3950,44.2250],[15.3650,44.2250],[15.3350,44.2200],[15.3000,44.2200]] },
        { name: 'شارع الخمسين الجنوبي', hw: true, pts: [[15.3050,44.1700],[15.3050,44.1950],[15.3050,44.2250]] },
        { name: 'شارع السبعين الرئيسي', hw: true, pts: [[15.3450,44.2050],[15.3320,44.2050],[15.3250,44.2050],[15.3050,44.2050]] },
        { name: 'شارع الزبيري الرئيسي', hw: true, pts: [[15.3480,44.1720],[15.3520,44.1880],[15.3530,44.1980],[15.3530,44.2150]] },
        { name: 'شارع الدائري الغربي', hw: true, pts: [[15.3800,44.1780],[15.3680,44.1830],[15.3620,44.1865],[15.3585,44.1880],[15.3520,44.1880],[15.3420,44.1890]] },
        { name: 'شارع حدة الرئيسي', hw: true, pts: [[15.3520,44.1980],[15.3400,44.1940],[15.3280,44.1920],[15.3100,44.1850]] },
        { name: 'شارع هائل التجاري', hw: false, pts: [[15.3700,44.1830],[15.3620,44.1830],[15.3520,44.1840]] },
        { name: 'شارع الرقاص', hw: false, pts: [[15.3700,44.1800],[15.3600,44.1810],[15.3520,44.1820]] },
        { name: 'شارع بغداد', hw: false, pts: [[15.3520,44.1920],[15.3440,44.1920],[15.3380,44.1920]] },
        { name: 'شارع الجزائر', hw: false, pts: [[15.3400,44.1880],[15.3400,44.1950],[15.3400,44.2050]] },
        { name: 'شارع عمان', hw: false, pts: [[15.3480,44.2000],[15.3320,44.2000]] },
        { name: 'شارع علي عبدالمغني', hw: false, pts: [[15.3600,44.2050],[15.3530,44.2080],[15.3520,44.2120]] },
        { name: 'شارع المطار', hw: true, pts: [[15.3850,44.2150],[15.4200,44.2200],[15.4600,44.2250]] },
        { name: 'شارع تعز العام', hw: true, pts: [[15.3520,44.2160],[15.3350,44.2160],[15.3200,44.2160],[15.2950,44.2200]] },
        { name: 'شارع مأرب والنصر', hw: true, pts: [[15.3850,44.2200],[15.3850,44.2600]] },
        { name: 'شارع التلفزيون', hw: false, pts: [[15.3820,44.2050],[15.3850,44.2150],[15.3900,44.2250]] },
        { name: 'شارع الرباط', hw: false, pts: [[15.3585,44.1880],[15.3585,44.1960],[15.3585,44.2050]] },
        { name: 'شارع القصر الجمهوري', hw: false, pts: [[15.3530,44.2050],[15.3530,44.2150],[15.3520,44.2250]] },
        { name: 'شارع الثلاثين', hw: false, pts: [[15.3780,44.1680],[15.3780,44.1780],[15.3760,44.1920]] },
        { name: 'شارع الخمسين - حدة', hw: true, pts: [[15.3100,44.1750],[15.3100,44.1850],[15.3120,44.2050]] },
        // عدن
        { name: 'طريق الجسر البحري', hw: true, pts: [[12.8350,45.0150],[12.8150,45.0250],[12.7980,45.0350]] },
        { name: 'شارع مدرم الرئيسي', hw: true, pts: [[12.7880,44.9950],[12.7870,45.0150]] },
        { name: 'شارع أروى', hw: false, pts: [[12.7750,45.0300],[12.7780,45.0420]] },
        { name: 'شارع التسعين', hw: true, pts: [[12.8550,44.9900],[12.8550,45.0250],[12.8610,45.0400]] },
        { name: 'طريق مطار عدن', hw: true, pts: [[12.8250,45.0300],[12.8350,45.0400]] },
        // تعز
        { name: 'شارع جمال عبدالناصر', hw: true, pts: [[13.5850,44.0050],[13.5780,44.0180],[13.5750,44.0300]] },
        { name: 'طريق الحوبان', hw: true, pts: [[13.6050,44.0550],[13.5900,44.0400],[13.5780,44.0280]] },
        { name: 'شارع 26 سبتمبر', hw: false, pts: [[13.5820,44.0150],[13.5730,44.0160]] },
        { name: 'طريق بير باشا', hw: true, pts: [[13.5780,43.9850],[13.5800,44.0050]] },
        // الحديدة
        { name: 'شارع صنعاء - الحديدة', hw: true, pts: [[14.8100,42.9850],[14.7950,42.9650],[14.7900,42.9550]] },
        { name: 'كورنيش الحديدة', hw: true, pts: [[14.8350,42.9350],[14.8050,42.9450],[14.7800,42.9500]] },
        // إب
        { name: 'شارع تعز العام - إب', hw: true, pts: [[13.9850,44.1750],[13.9650,44.1700],[13.9450,44.1650]] },
        { name: 'شارع العدين', hw: true, pts: [[13.9700,44.1750],[13.9720,44.1550],[13.9750,44.1400]] },
        // المكلا
        { name: 'شارع الستين - المكلا', hw: true, pts: [[14.5450,49.1100],[14.5380,49.1250],[14.5300,49.1450]] },
        // مأرب وذمار
        { name: 'الشارع العام - مأرب', hw: true, pts: [[15.4850,45.3100],[15.4650,45.3250],[15.4450,45.3400]] },
        { name: 'شارع صنعاء تعز - ذمار', hw: true, pts: [[14.5650,44.4000],[14.5450,44.4050],[14.5250,44.4100]] }
    ];

    var YEMEN_ROUNDABOUTS = [
        { name: 'جولة الضبيبي', lat: 15.3585, lng: 44.1880 },
        { name: 'جولة كنتاكي / الرويشان', lat: 15.3510, lng: 44.1980 },
        { name: 'جولة المصباحي', lat: 15.3280, lng: 44.1920 },
        { name: 'جولة عصر', lat: 15.3460, lng: 44.1720 },
        { name: 'جولة مذبح', lat: 15.3780, lng: 44.1680 },
        { name: 'جولة الساعة / الحصبة', lat: 15.3820, lng: 44.2050 },
        { name: 'باب اليمن', lat: 15.3530, lng: 44.2155 },
        { name: 'جولة السبعين', lat: 15.3250, lng: 44.2050 },
        { name: 'جولة شميلة', lat: 15.3200, lng: 44.2160 },
        { name: 'جولة سبأ', lat: 15.3720, lng: 44.2120 },
        { name: 'جولة القادسية', lat: 15.3380, lng: 44.1820 },
        { name: 'جولة كالتكس', lat: 12.8350, lng: 45.0150 },
        { name: 'جولة ريجل', lat: 12.8120, lng: 45.0350 },
        { name: 'جولة العواضي', lat: 13.5780, lng: 44.0180 },
        { name: 'جولة الحوبان', lat: 13.6020, lng: 44.0480 },
        { name: 'دوار الساعة', lat: 14.7950, lng: 42.9550 },
        { name: 'جولة العدين', lat: 13.9720, lng: 44.1550 }
    ];

    function attach(map, options) {
        if (!map || !global.L) return null;
        options = options || {};

        var paneName = 'yemenVectorPane';
        if (!map.getPane(paneName)) {
            map.createPane(paneName);
        }
        var pane = map.getPane(paneName);
        pane.style.zIndex = '245';
        pane.style.pointerEvents = 'none';

        var canvas = document.createElement('canvas');
        canvas.style.position = 'absolute';
        canvas.style.top = '0';
        canvas.style.left = '0';
        canvas.style.pointerEvents = 'none';
        pane.appendChild(canvas);

        var rafId = null;

        function hash2d(ix, iy) {
            var n = Math.sin(ix * 127.1 + iy * 311.7) * 43758.5453123;
            return n - Math.floor(n);
        }

        function draw3DBox(ctx, x, y, w, h, extrudePx, topColor, sideColor, frontColor, strokeColor) {
            // Side extrusion (subtle isometric northeast lift)
            var dx = extrudePx * 0.38;
            var dy = -extrudePx;

            // Right wall
            ctx.beginPath();
            ctx.moveTo(x + w, y);
            ctx.lineTo(x + w + dx, y + dy);
            ctx.lineTo(x + w + dx, y + h + dy);
            ctx.lineTo(x + w, y + h);
            ctx.closePath();
            ctx.fillStyle = sideColor;
            ctx.fill();

            // Front wall
            ctx.beginPath();
            ctx.moveTo(x, y);
            ctx.lineTo(x + dx, y + dy);
            ctx.lineTo(x + w + dx, y + dy);
            ctx.lineTo(x + w, y);
            ctx.closePath();
            ctx.fillStyle = frontColor;
            ctx.fill();

            // Roof
            ctx.fillStyle = topColor;
            ctx.fillRect(x + dx, y + dy, w, h);
            if (strokeColor) {
                ctx.strokeStyle = strokeColor;
                ctx.lineWidth = 0.8;
                ctx.strokeRect(x + dx, y + dy, w, h);
            }
        }

        function draw() {
            rafId = null;
            var size = map.getSize();
            if (!size || size.x <= 0 || size.y <= 0) return;

            var dpr = Math.min(window.devicePixelRatio || 1, 2);
            if (canvas.width !== Math.round(size.x * dpr) || canvas.height !== Math.round(size.y * dpr)) {
                canvas.width = Math.round(size.x * dpr);
                canvas.height = Math.round(size.y * dpr);
                canvas.style.width = size.x + 'px';
                canvas.style.height = size.y + 'px';
            }

            var topLeft = map.containerPointToLayerPoint([0, 0]);
            L.DomUtil.setPosition(canvas, topLeft);

            var ctx = canvas.getContext('2d');
            if (!ctx) return;
            ctx.save();
            ctx.scale(dpr, dpr);
            ctx.clearRect(0, 0, size.x, size.y);

            var is3D = typeof options.getIs3D === 'function' ? !!options.getIs3D() : false;
            var hasTiles = typeof options.getHasRasterTiles === 'function' ? !!options.getHasRasterTiles() : false;
            var isNight = typeof options.getIsNightMode === 'function' ? !!options.getIsNightMode() : false;
            var zoom = map.getZoom();
            var bounds = map.getBounds().pad(0.25);

            // عندما تكون البلاطات غائبة/أوفلاين، نرسم أرضية فيكتور غنية بدلاً من الشاشة السوداء
            var vectorOpacity = hasTiles ? (is3D ? 0.42 : 0.16) : 1.0;

            if (!hasTiles) {
                ctx.fillStyle = isNight ? '#0B1322' : '#101C2D';
                ctx.fillRect(0, 0, size.x, size.y);

                // شبكة إحصائية خفيفة للكتل العمرانية عند انقطاع البلاطات
                ctx.strokeStyle = 'rgba(56, 189, 248, 0.06)';
                ctx.lineWidth = 1;
                var gridStep = zoom >= 16 ? 48 : zoom >= 14 ? 56 : 72;
                var center = map.getCenter();
                var pxStep = gridStep;
                var offX = ((Math.round(center.lng * 10000) % pxStep) + pxStep) % pxStep;
                var offY = ((Math.round(center.lat * 10000) % pxStep) + pxStep) % pxStep;
                for (var gx = -offX; gx < size.x; gx += pxStep) {
                    ctx.beginPath(); ctx.moveTo(gx, 0); ctx.lineTo(gx, size.y); ctx.stroke();
                }
                for (var gy = -offY; gy < size.y; gy += pxStep) {
                    ctx.beginPath(); ctx.moveTo(0, gy); ctx.lineTo(size.x, gy); ctx.stroke();
                }
            }

            // 1. الحدائق والمسطحات المائية
            for (var p = 0; p < YEMEN_PARKS.length; p++) {
                var pk = YEMEN_PARKS[p];
                if (!bounds.contains([pk.lat, pk.lng])) continue;
                var dLat = (pk.hM / 111320) * 0.5;
                var dLng = (pk.wM / (111320 * Math.cos(pk.lat * Math.PI / 180))) * 0.5;
                var p1 = map.latLngToContainerPoint([pk.lat + dLat, pk.lng - dLng]);
                var p2 = map.latLngToContainerPoint([pk.lat - dLat, pk.lng + dLng]);
                var rw = Math.max(12, p2.x - p1.x);
                var rh = Math.max(10, p2.y - p1.y);
                ctx.fillStyle = pk.water
                    ? 'rgba(14, 116, 144, ' + (0.42 * vectorOpacity) + ')'
                    : 'rgba(16, 185, 129, ' + (0.28 * vectorOpacity) + ')';
                ctx.strokeStyle = pk.water
                    ? 'rgba(56, 189, 248, ' + (0.65 * vectorOpacity) + ')'
                    : 'rgba(52, 211, 153, ' + (0.55 * vectorOpacity) + ')';
                ctx.lineWidth = 1.4;
                ctx.beginPath();
                if (ctx.roundRect) ctx.roundRect(p1.x, p1.y, rw, rh, 8);
                else ctx.rect(p1.x, p1.y, rw, rh);
                ctx.fill();
                ctx.stroke();

                if (zoom >= 13 && !hasTiles) {
                    ctx.fillStyle = pk.water ? 'rgba(186, 230, 253, 0.92)' : 'rgba(167, 243, 208, 0.92)';
                    ctx.font = 'bold 11px sans-serif';
                    ctx.textAlign = 'center';
                    ctx.fillText(pk.name, p1.x + rw * 0.5, p1.y + rh * 0.5 + 4);
                }
            }

            // 2. المباني ثلاثية الأبعاد (Extruded 3D Buildings) على امتداد الأحياء والشوارع عند التكبير أو تفعيل 3D
            if ((is3D || !hasTiles) && zoom >= 14) {
                var cellDeg = zoom >= 16 ? 0.0011 : 0.0020;
                var startLat = Math.floor(bounds.getSouth() / cellDeg) * cellDeg;
                var endLat = bounds.getNorth();
                var startLng = Math.floor(bounds.getWest() / cellDeg) * cellDeg;
                var endLng = bounds.getEast();
                var maxBld = 160;
                var bldCount = 0;

                for (var la = startLat; la <= endLat && bldCount < maxBld; la += cellDeg) {
                    var ix = Math.round(la / cellDeg);
                    for (var lo = startLng; lo <= endLng && bldCount < maxBld; lo += cellDeg) {
                        var iy = Math.round(lo / cellDeg);
                        var hVal = hash2d(ix, iy);
                        if (hVal < 0.42) continue;

                        var bLat = la + (hash2d(ix + 3, iy) - 0.5) * cellDeg * 0.65;
                        var bLng = lo + (hash2d(ix, iy + 7) - 0.5) * cellDeg * 0.65;
                        var pt = map.latLngToContainerPoint([bLat, bLng]);
                        if (pt.x < -30 || pt.y < -30 || pt.x > size.x + 30 || pt.y > size.y + 30) continue;

                        var bw = (zoom >= 16 ? 18 : 11) + Math.round(hash2d(ix + 11, iy) * (zoom >= 16 ? 18 : 10));
                        var bh = (zoom >= 16 ? 14 : 9) + Math.round(hash2d(ix, iy + 13) * (zoom >= 16 ? 16 : 9));

                        if (is3D) {
                            var heightPx = 8 + Math.round(hash2d(ix + 19, iy + 5) * (zoom >= 16 ? 26 : 14));
                            var alpha = hasTiles ? 0.55 : 0.88;
                            draw3DBox(
                                ctx,
                                pt.x - bw * 0.5,
                                pt.y - bh * 0.5,
                                bw,
                                bh,
                                heightPx,
                                'rgba(51, 65, 85, ' + alpha + ')',
                                'rgba(30, 41, 59, ' + alpha + ')',
                                'rgba(71, 85, 105, ' + alpha + ')',
                                'rgba(56, 189, 248, ' + (0.35 * alpha) + ')'
                            );
                        } else if (!hasTiles) {
                            ctx.fillStyle = 'rgba(30, 41, 59, 0.72)';
                            ctx.strokeStyle = 'rgba(71, 85, 105, 0.45)';
                            ctx.lineWidth = 0.8;
                            ctx.fillRect(pt.x - bw * 0.5, pt.y - bh * 0.5, bw, bh);
                            ctx.strokeRect(pt.x - bw * 0.5, pt.y - bh * 0.5, bw, bh);
                        }
                        bldCount++;
                    }
                }
            }

            // 3. شبكة الطرق والشوارع الرئيسية والفرعية
            var roadLabelsToDraw = [];
            for (var r = 0; r < YEMEN_ROADS.length; r++) {
                var rd = YEMEN_ROADS[r];
                var pts = [];
                var anyInBounds = false;
                for (var k = 0; k < rd.pts.length; k++) {
                    var ll = rd.pts[k];
                    if (bounds.contains(ll)) anyInBounds = true;
                    pts.push(map.latLngToContainerPoint(ll));
                }
                if (!anyInBounds && pts.length < 2) continue;

                // Outer casing
                ctx.beginPath();
                for (var k2 = 0; k2 < pts.length; k2++) {
                    if (k2 === 0) ctx.moveTo(pts[k2].x, pts[k2].y);
                    else ctx.lineTo(pts[k2].x, pts[k2].y);
                }
                ctx.lineCap = 'round';
                ctx.lineJoin = 'round';
                var baseWidth = rd.hw ? (zoom >= 16 ? 13 : zoom >= 14 ? 9 : 5.5) : (zoom >= 16 ? 8 : zoom >= 14 ? 5.5 : 3.5);
                ctx.strokeStyle = rd.hw
                    ? 'rgba(180, 83, 9, ' + (0.85 * vectorOpacity) + ')'
                    : 'rgba(51, 65, 85, ' + (0.82 * vectorOpacity) + ')';
                ctx.lineWidth = baseWidth + 3;
                ctx.stroke();

                // Inner road surface
                ctx.strokeStyle = rd.hw
                    ? 'rgba(245, 158, 11, ' + (0.90 * vectorOpacity) + ')'
                    : 'rgba(100, 116, 139, ' + (0.85 * vectorOpacity) + ')';
                ctx.lineWidth = baseWidth;
                ctx.stroke();

                // Center dashed lane divider for major highways at zoom >= 15
                if (rd.hw && zoom >= 15 && !hasTiles) {
                    ctx.save();
                    ctx.setLineDash([8, 8]);
                    ctx.strokeStyle = 'rgba(254, 240, 138, 0.68)';
                    ctx.lineWidth = 1.2;
                    ctx.stroke();
                    ctx.restore();
                }

                if (zoom >= 13 && !hasTiles && pts.length >= 2) {
                    var midIdx = Math.floor(pts.length / 2);
                    var pA = pts[Math.max(0, midIdx - 1)];
                    var pB = pts[midIdx];
                    var mx = (pA.x + pB.x) * 0.5;
                    var my = (pA.y + pB.y) * 0.5;
                    if (mx > 40 && mx < size.x - 40 && my > 60 && my < size.y - 60) {
                        roadLabelsToDraw.push({ name: rd.name, x: mx, y: my, hw: rd.hw });
                    }
                }
            }

            // 4. الجولات والتقاطعات الدائرية
            for (var rb = 0; rb < YEMEN_ROUNDABOUTS.length; rb++) {
                var rbt = YEMEN_ROUNDABOUTS[rb];
                if (!bounds.contains([rbt.lat, rbt.lng])) continue;
                var rp = map.latLngToContainerPoint([rbt.lat, rbt.lng]);
                var rad = zoom >= 16 ? 13 : zoom >= 14 ? 9 : 6;
                ctx.beginPath();
                ctx.arc(rp.x, rp.y, rad, 0, Math.PI * 2);
                ctx.fillStyle = 'rgba(15, 23, 42, ' + (0.92 * vectorOpacity) + ')';
                ctx.fill();
                ctx.lineWidth = 3;
                ctx.strokeStyle = 'rgba(56, 189, 248, ' + (0.95 * vectorOpacity) + ')';
                ctx.stroke();

                if (zoom >= 14 && !hasTiles) {
                    ctx.fillStyle = 'rgba(224, 242, 254, 0.95)';
                    ctx.font = 'bold 10.5px sans-serif';
                    ctx.textAlign = 'center';
                    ctx.fillText('🔄 ' + rbt.name, rp.x, rp.y - rad - 6);
                }
            }

            // 5. تسميات الشوارع الرئيسية فوق الفيكتور عند غياب البلاطات
            if (!hasTiles && roadLabelsToDraw.length > 0) {
                ctx.font = 'bold 11px sans-serif';
                ctx.textAlign = 'center';
                for (var rl = 0; rl < roadLabelsToDraw.length; rl++) {
                    var lbl = roadLabelsToDraw[rl];
                    var tw = ctx.measureText(lbl.name).width + 14;
                    ctx.fillStyle = 'rgba(15, 23, 42, 0.88)';
                    ctx.strokeStyle = lbl.hw ? 'rgba(245, 158, 11, 0.65)' : 'rgba(148, 163, 184, 0.45)';
                    ctx.lineWidth = 1;
                    ctx.beginPath();
                    if (ctx.roundRect) ctx.roundRect(lbl.x - tw * 0.5, lbl.y - 10, tw, 20, 6);
                    else ctx.rect(lbl.x - tw * 0.5, lbl.y - 10, tw, 20);
                    ctx.fill();
                    ctx.stroke();
                    ctx.fillStyle = lbl.hw ? '#FDE68A' : '#E2E8F0';
                    ctx.fillText(lbl.name, lbl.x, lbl.y + 4);
                }
            }

            ctx.restore();
        }

        function scheduleDraw() {
            if (rafId !== null) return;
            rafId = (global.requestAnimationFrame || function(fn) { return setTimeout(fn, 16); })(draw);
        }

        map.on('move moveend zoom zoomend resize viewreset', scheduleDraw);
        scheduleDraw();

        return {
            redraw: scheduleDraw,
            destroy: function() {
                if (rafId !== null && global.cancelAnimationFrame) global.cancelAnimationFrame(rafId);
                map.off('move moveend zoom zoomend resize viewreset', scheduleDraw);
                if (canvas.parentNode) canvas.parentNode.removeChild(canvas);
            }
        };
    }

    global.YemenVectorBasemap = {
        attach: attach
    };
})(window);
