(function () {
  'use strict';

  var lastResult = null;
  var shownTrips = 0;
  var PAGE = 60;
  var filteredTrips = [];

  function $(id) { return document.getElementById(id); }
  function esc(s) {
    return String(s).replace(/[&<>"']/g, function (c) {
      return {'&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'}[c];
    });
  }
  function fmt(n, d) {
    if (d === undefined) d = 0;
    return Number(n).toLocaleString('en-IN', {minimumFractionDigits: d, maximumFractionDigits: d});
  }
  function getJson(url) {
    return fetch(url).then(function (r) {
      return r.json().then(function (body) {
        if (!r.ok) throw new Error(body.error || ('Request failed (' + r.status + ')'));
        return body;
      });
    });
  }
  function tile(value, label, cls) {
    return '<div class="tile ' + (cls || '') + '"><div class="v">' + value + '</div><div class="l">' + esc(label) + '</div></div>';
  }
  // count-up animation: number in black, unit in grey
  function animateNumbers(root) {
    var reduce = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    Array.prototype.forEach.call(root.querySelectorAll('.v'), function (el) {
      var m = /^([-+]?[\d,]*\.?\d+)(.*)$/.exec(el.textContent.trim());
      if (!m) return;
      var plus = m[1].charAt(0) === '+';
      var target = parseFloat(m[1].replace(/,/g, ''));
      var dec = (m[1].split('.')[1] || '').length;
      var unit = m[2];
      function show(v) {
        var t = Math.abs(v).toLocaleString('en-IN', {minimumFractionDigits: dec, maximumFractionDigits: dec});
        var sign = v < 0 ? '-' : (plus ? '+' : '');
        el.innerHTML = sign + t + '<span class="u">' + esc(unit) + '</span>';
      }
      if (reduce) { show(target); return; }
      var start = null;
      function step(ts) {
        if (start === null) start = ts;
        var p = Math.min((ts - start) / 900, 1);
        show(target * (1 - Math.pow(1 - p, 3)));
        if (p < 1) requestAnimationFrame(step);
      }
      requestAnimationFrame(step);
    });
  }
  function miniTable(title, map) {
    var rows = '';
    Object.keys(map).forEach(function (k) {
      rows += '<tr><td>' + esc(k) + '</td><td class="num">' + fmt(map[k]) + '</td></tr>';
    });
    return '<div><table><tr><th>' + esc(title) + '</th><th class="num">Count</th></tr>' + rows + '</table></div>';
  }

  // ------------------------------------------------------------ screen 1
  function loadSummary() {
    getJson('/api/summary').then(function (s) {
      $('data-tiles').innerHTML =
        tile(fmt(s.ordersValid), 'Valid orders (of ' + fmt(s.ordersRead) + ' read)') +
        tile(fmt(s.ordersRejected), 'Rejected orders', s.ordersRejected === 0 ? 'good' : '') +
        tile(fmt(s.vehiclesUsable), 'Usable vehicles (of ' + fmt(s.vehiclesRead) + ')') +
        tile(fmt(s.vehiclesNotAvailable), 'Vehicles not available (maintenance)') +
        tile(fmt(s.totalWeightKg) + ' kg', 'Total package weight') +
        tile(fmt(s.baseline.totalDistanceKm) + ' km', 'Baseline planned distance') +
        tile(fmt(s.baseline.onTimeRatePct, 1) + '%', 'Baseline on-time rate');
      $('h-orders').textContent = fmt(s.ordersValid);
      $('h-veh').textContent = fmt(s.vehiclesUsable);
      $('h-km').textContent = fmt(s.baseline.totalDistanceKm);
      animateNumbers($('data-tiles'));
      $('data-tables').innerHTML =
        miniTable('Orders by hub', s.ordersByHub) +
        miniTable('Orders by priority', s.ordersByPriority) +
        miniTable('Orders by required vehicle', s.ordersByVehicleType) +
        miniTable('Usable fleet (hub | type)', s.usableFleet);
      var errors = s.issues.filter(function (i) { return i.severity === 'ERROR'; }).length;
      $('issues-summary').textContent = 'Validation messages (' + errors + ' errors, ' + (s.issues.length - errors) + ' notes)';
      $('issues-list').innerHTML = s.issues.length === 0
        ? '<div>No problems found in the data.</div>'
        : s.issues.map(function (i) {
          return '<div><b>' + esc(i.severity) + '</b> ' + esc(i.entity) + ' ' + esc(i.where) + ': ' + esc(i.message) + '</div>';
        }).join('');
    }).catch(function (e) {
      $('data-tiles').innerHTML = '<div class="error">Could not load data summary: ' + esc(e.message) + '</div>';
    });
  }

  // ------------------------------------------------------------ screen 2
  function buildQuery() {
    return '?speed=' + encodeURIComponent($('c-speed').value) +
      '&localHop=' + encodeURIComponent($('c-hop').value) +
      '&maxDays=' + encodeURIComponent($('c-days').value) +
      '&priority=' + $('c-priority').checked +
      '&multiDrop=' + $('c-multi').checked +
      '&allowLarger=' + $('c-larger').checked;
  }

  function run() {
    var btn = $('run-btn');
    btn.disabled = true;
    btn.querySelector('.spin').hidden = false;
    $('run-label').textContent = 'Planning...';
    $('run-status').textContent = '';
    $('run-error').hidden = true;
    getJson('/api/optimize' + buildQuery()).then(function (res) {
      lastResult = res;
      renderKpis(res);
      renderPlan(res);
      renderUnallocated(res);
      $('run-status').textContent = 'Done: ' + fmt(res.trips.length) + ' trips planned.';
      $('screen-kpi').scrollIntoView({behavior: 'smooth'});
    }).catch(function (e) {
      $('run-error').textContent = e.message;
      $('run-error').hidden = false;
      $('run-status').textContent = '';
    }).then(function () {
      btn.disabled = false;
      btn.querySelector('.spin').hidden = true;
      $('run-label').textContent = 'Run optimization';
    });
  }

  // ------------------------------------------------------------ screen 3
  function fmtKpi(v, unit) {
    if (unit === 'INR') return '&#8377; ' + fmt(v);
    if (unit === '%' || unit === 'min') return fmt(v, 1) + (unit === '%' ? '%' : '');
    if (unit === 'days') return fmt(v);
    return fmt(v);
  }

  function renderKpis(res) {
    $('screen-kpi').hidden = false;
    var rows = res.comparison;
    function row(name) { return rows.filter(function (r) { return r.kpi === name; })[0]; }
    var dist = row('Total distance'), cost = row('Estimated cost'), ont = row('On-time deliveries');
    $('kpi-headline').innerHTML =
      tile(dist.change, 'Distance (' + fmt(dist.baseline) + ' to ' + fmt(dist.optimized) + ' km)', dist.improved ? 'good' : '') +
      tile(cost.change, 'Cost (lower is better)', cost.improved ? 'good' : '') +
      tile(fmt(res.optimized.loadUtilisationPct, 1) + '%', 'Load utilisation (was ' + fmt(res.baseline.loadUtilisationPct, 1) + '%)', 'good') +
      tile(fmt(res.optimized.allocationRatePct, 1) + '%', 'Orders planned');

    var html = '<tr><th>KPI</th><th class="num">Baseline</th><th class="num">Optimized</th><th class="num">Change</th><th>Compare</th></tr>';
    rows.forEach(function (r) {
      var max = Math.max(r.baseline, r.optimized, 0.0001);
      var cls = r.improved ? 'good' : (r.change.indexOf('+0.0') === 0 || r.change.indexOf('-0.0') === 0 ? '' : 'bad');
      html += '<tr><td>' + esc(r.kpi) + ' <span class="muted">(' + esc(r.unit) + ', ' + (r.lowerIsBetter ? 'lower' : 'higher') + ' is better)</span></td>' +
        '<td class="num">' + fmtKpi(r.baseline, r.unit) + '</td>' +
        '<td class="num">' + fmtKpi(r.optimized, r.unit) + '</td>' +
        '<td class="num ' + cls + '">' + esc(r.change) + '</td>' +
        '<td class="bars"><div class="bar b" data-w="' + (r.baseline / max * 100) + '"></div>' +
        '<div class="bar o" data-w="' + (r.optimized / max * 100) + '"></div></td></tr>';
    });
    $('kpi-table').innerHTML = html;
    animateNumbers($('kpi-headline'));
    setTimeout(growBars, 60);
    $('kpi-note').innerHTML = 'Grey bar = baseline, black bar = optimized. Baseline = existing plan in the data (one order per trip). ' +
      'Optimized trips include the return to the hub, so the distance saving is a careful (conservative) figure. ' +
      'Baseline on-time and delay come from the data; optimized values are estimated with the same rule (delay of 12 min or less is On Time).';

    var maxKm = Math.max.apply(null, res.perDay.map(function (x) { return x.distanceKm; }));
    var d = '<tr><th>Day</th><th class="num">Trips</th><th class="num">Orders</th><th class="num">Distance (km)</th></tr>';
    res.perDay.forEach(function (x) {
      d += '<tr><td>Day ' + x.day + '</td><td class="num">' + x.trips + '</td><td class="num">' + x.orders +
        '</td><td class="num"><span class="daybar" data-w="' + (x.distanceKm / maxKm * 80) + '"></span>' + fmt(x.distanceKm, 1) + '</td></tr>';
    });
    $('day-table').innerHTML = d;
    setTimeout(growBars, 60);
  }

  function growBars() {
    Array.prototype.forEach.call(document.querySelectorAll('[data-w]'), function (el) {
      if (el.classList.contains('daybar')) el.style.width = el.getAttribute('data-w') + 'px';
      else el.style.width = el.getAttribute('data-w') + '%';
    });
  }

  // ------------------------------------------------------------ screen 4
  function fillSelect(id, values, allLabel) {
    var sel = $(id);
    sel.innerHTML = '<option value="">' + allLabel + '</option>' + values.map(function (v) {
      return '<option value="' + esc(v) + '">' + esc(v) + '</option>';
    }).join('');
  }
  function uniq(arr) {
    return arr.filter(function (v, i) { return arr.indexOf(v) === i; });
  }

  function renderPlan(res) {
    $('screen-plan').hidden = false;
    fillSelect('f-day', uniq(res.trips.map(function (t) { return 'Day ' + t.day; })), 'All days');
    fillSelect('f-hub', uniq(res.trips.map(function (t) { return t.hub; })).sort(), 'All hubs');
    fillSelect('f-type', uniq(res.trips.map(function (t) { return t.vehicleType; })).sort(), 'All types');
    applyFilters();
  }

  function applyFilters() {
    if (!lastResult) return;
    var day = $('f-day').value, hub = $('f-hub').value, type = $('f-type').value;
    filteredTrips = lastResult.trips.filter(function (t) {
      return (!day || ('Day ' + t.day) === day) && (!hub || t.hub === hub) && (!type || t.vehicleType === type);
    });
    shownTrips = 0;
    $('plan-table').innerHTML =
      '<thead><tr><th>Trip</th><th>Day</th><th>Hub</th><th>Vehicle</th><th class="num">Stops</th>' +
      '<th class="num">Load / capacity (kg)</th><th class="num">Distance (km)</th><th class="num">Cost (&#8377;)</th><th>Time</th></tr></thead><tbody id="plan-body"></tbody>';
    showMore();
  }

  function showMore() {
    var body = $('plan-body');
    var end = Math.min(shownTrips + PAGE, filteredTrips.length);
    var html = '';
    for (var i = shownTrips; i < end; i++) {
      var t = filteredTrips[i];
      html += '<tr class="trip" data-i="' + i + '"><td><span class="chev">&#9656;</span>' + t.id + '</td><td>' + t.day + '</td><td>' + esc(t.hub) + '</td>' +
        '<td>' + esc(t.vehicleId) + ' (' + esc(t.vehicleType) + ')</td><td class="num">' + t.stops.length + '</td>' +
        '<td class="num">' + fmt(t.loadKg, 1) + ' / ' + fmt(t.capacityKg) +
        '<span class="loadbar"><i style="width:' + Math.min(100, t.loadKg / t.capacityKg * 100) + '%"></i></span></td>' +
        '<td class="num">' + fmt(t.distanceKm, 1) + '</td><td class="num">' + fmt(t.costInr) + '</td>' +
        '<td>' + t.start + ' - ' + t.end + '</td></tr>';
    }
    body.insertAdjacentHTML('beforeend', html);
    shownTrips = end;
    $('plan-count').textContent = 'Showing ' + fmt(shownTrips) + ' of ' + fmt(filteredTrips.length) + ' trips. Click a trip to see its stops.';
    $('more-btn').hidden = shownTrips >= filteredTrips.length;
  }

  function toggleStops(tr) {
    var next = tr.nextElementSibling;
    if (next && next.classList.contains('stops')) { next.remove(); tr.classList.remove('open'); return; }
    tr.classList.add('open');
    var t = filteredTrips[Number(tr.getAttribute('data-i'))];
    var h = '<tr class="stops"><td colspan="9"><table><tr><th>Order</th><th>Zone</th><th>Priority</th><th>Window</th>' +
      '<th class="num">Weight (kg)</th><th>Arrival</th><th class="num">Delay (min)</th></tr>';
    t.stops.forEach(function (s) {
      h += '<tr><td>' + esc(s.orderId) + '</td><td>' + esc(s.zone) + '</td><td><span class="pill-p ' + esc(s.priority) + '">' + esc(s.priority) + '</span></td>' +
        '<td>' + esc(s.window) + '</td><td class="num">' + fmt(s.weightKg, 1) + '</td><td>' + s.arrival + '</td>' +
        '<td class="num ' + (s.onTime ? '' : 'late') + '">' + fmt(s.delayMin, 1) + '</td></tr>';
    });
    h += '</table></td></tr>';
    tr.insertAdjacentHTML('afterend', h);
  }

  // ------------------------------------------------------------ screen 5
  function renderUnallocated(res) {
    $('screen-unalloc').hidden = false;
    if (res.unallocated.length === 0) {
      $('unalloc-body').innerHTML = '<p class="good">All ' + fmt(res.optimized.totalOrders) + ' orders were planned. No order was dropped.</p>';
      return;
    }
    var h = '<p>' + fmt(res.unallocated.length) + ' orders were not planned. Each one has a reason.</p>' +
      '<table><tr><th>Order</th><th>Hub</th><th>Zone</th><th class="num">Weight (kg)</th><th>Reason</th></tr>';
    res.unallocated.slice(0, 300).forEach(function (u) {
      h += '<tr><td>' + esc(u.orderId) + '</td><td>' + esc(u.hub) + '</td><td>' + esc(u.zone) + '</td>' +
        '<td class="num">' + fmt(u.weightKg, 1) + '</td><td>' + esc(u.reason) + '</td></tr>';
    });
    $('unalloc-body').innerHTML = h + '</table>';
  }

  // ------------------------------------------------------------ wiring
  document.addEventListener('DOMContentLoaded', function () {
    document.documentElement.classList.add('js');
    loadSummary();
    $('run-btn').addEventListener('click', run);
    $('nav-run').addEventListener('click', function () { $('screen-controls').scrollIntoView(); run(); });
    $('hero-run').addEventListener('click', function () { $('screen-controls').scrollIntoView(); run(); });

    // quick scenarios
    var SC = {
      'default': {priority: true, multi: true, larger: true},
      'same': {priority: true, multi: true, larger: false},
      'nop': {priority: false, multi: true, larger: true},
      'single': {priority: true, multi: false, larger: true}
    };
    Array.prototype.forEach.call(document.querySelectorAll('.chipbtn'), function (b) {
      b.addEventListener('click', function () {
        var c = SC[b.getAttribute('data-s')];
        $('c-priority').checked = c.priority; $('c-multi').checked = c.multi; $('c-larger').checked = c.larger;
        Array.prototype.forEach.call(document.querySelectorAll('.chipbtn'), function (x) { x.classList.remove('on'); });
        b.classList.add('on');
        run();
      });
    });

    // nav: shadow on scroll, active link, links that need a result run first
    window.addEventListener('scroll', function () { $('nav').classList.toggle('scrolled', window.scrollY > 10); });
    Array.prototype.forEach.call(document.querySelectorAll('[data-needs-run]'), function (a) {
      a.addEventListener('click', function (ev) {
        if (!lastResult) { ev.preventDefault(); $('screen-controls').scrollIntoView(); run(); }
      });
    });
    if ('IntersectionObserver' in window) {
      var seen = new IntersectionObserver(function (es) {
        es.forEach(function (e) { if (e.isIntersecting) { e.target.classList.add('in'); } });
      }, {threshold: 0.08});
      Array.prototype.forEach.call(document.querySelectorAll('.reveal'), function (el) { seen.observe(el); });
      var act = new IntersectionObserver(function (es) {
        es.forEach(function (e) {
          if (!e.isIntersecting) return;
          Array.prototype.forEach.call(document.querySelectorAll('[data-nav]'), function (a) {
            a.classList.toggle('on', a.getAttribute('data-nav') === e.target.id);
          });
        });
      }, {rootMargin: '-45% 0px -50% 0px'});
      ['screen-data', 'screen-controls', 'screen-kpi', 'screen-plan'].forEach(function (id) { act.observe($(id)); });
    } else {
      Array.prototype.forEach.call(document.querySelectorAll('.reveal'), function (el) { el.classList.add('in'); });
    }
    ['f-day', 'f-hub', 'f-type'].forEach(function (id) { $(id).addEventListener('change', applyFilters); });
    $('more-btn').addEventListener('click', showMore);
    $('plan-table').addEventListener('click', function (ev) {
      var tr = ev.target.closest ? ev.target.closest('tr.trip') : null;
      if (tr) toggleStops(tr);
    });
  });
})();
