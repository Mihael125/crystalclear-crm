// Ayudante de la tienda dentro de la app. Solo prepara el carrito: nunca toca pagar.
// Cada función se llama cada medio segundo y devuelve {"estado": "..."} en texto JSON.
window.cc = window.cc || (function () {
  function visible(e) { return !!e && e.getClientRects().length > 0 }
  function texto(e) { return ((e && (e.innerText || e.textContent)) || '').replace(/\s+/g, ' ').trim() }
  function escribir(campo, valor) {
    var proto = campo.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype
    campo.focus()
    Object.getOwnPropertyDescriptor(proto, 'value').set.call(campo, String(valor))
    campo.dispatchEvent(new Event('input', { bubbles: true }))
    campo.dispatchEvent(new Event('change', { bubbles: true }))
    campo.blur()
  }
  // La página se dibuja antes de estar viva: lo que se escriba o toque antes se pierde.
  var nacida = Date.now()
  function viva(e) { return !document.querySelector('script[src]') || Object.keys(e).some(function (k) { return k.indexOf('__react') === 0 }) || Date.now() - nacida > 12000 }
  function r(estado, mas) { var o = mas || {}; o.estado = estado; return JSON.stringify(o) }
  function bloqueada() {
    var t = texto(document.body).slice(0, 3000)
    return t.length < 1500 && /access denied|something went wrong|unusual traffic/i.test(t)
  }

  // La comprobación de persona la hace la persona; aquí solo se espera.
  function verificar() {
    var t = texto(document.body).slice(0, 3000)
    return t.length < 1500 && (/verify you are (a )?human|security verification|press (&|and) hold|checking your browser/i.test(t) || /^just a moment/i.test(document.title))
  }

  // SupplyHouse: su propio cuadro "Paste Your List" recibe todo de una vez.
  var enviada = 0, quitados = []
  function supplyhouse(lista) {
    if (/viewCart/i.test(location.pathname)) return r('listo', { malos: quitados })
    if (verificar()) return r('verificar')
    if (bloqueada()) return r('bloqueada')
    var cuadro = [].find.call(document.querySelectorAll('textarea'), visible)
    var boton = [].find.call(document.querySelectorAll('button, input[type=submit]'), function (b) { return visible(b) && /^add to cart$/i.test(texto(b) || b.value || '') })
    // SupplyHouse no enciende su página hasta que alguien la mueve: basta con bajar hasta el cuadro.
    if (cuadro && !viva(cuadro)) { cuadro.scrollIntoView({ block: 'center' }); window.dispatchEvent(new Event('scroll')) }
    if (!cuadro || !boton || !viva(cuadro)) return r('cargando')
    if (!enviada) { escribir(cuadro, lista); enviada = Date.now(); setTimeout(function () { boton.click() }, 400); return r('enviando') }
    if (Date.now() - enviada < 1500) return r('enviando')
    if (/add to cart unsuccessful/i.test(texto(document.body))) {
      var lineas = cuadro.value.split('\n').filter(function (l) { return l.trim() })
      var malas = lineas.filter(function (l) {
        return [].some.call(document.querySelectorAll('div, li, p, span'), function (e) {
          var t = texto(e), resto = t.slice(l.trim().length).trim()
          return t.indexOf(l.trim()) === 0 && resto.length > 5 && resto.length < 160 && !lineas.some(function (o) { return resto.indexOf(o.trim()) >= 0 })
        })
      })
      if (!malas.length || malas.length === lineas.length) return r('rechazada', { malos: lineas.map(codigo) })
      quitados = quitados.concat(malas.map(codigo))
      escribir(cuadro, lineas.filter(function (l) { return malas.indexOf(l) < 0 }).join('\n'))
      enviada = Date.now(); setTimeout(function () { boton.click() }, 400)
      return r('enviando', { malos: quitados })
    }
    return Date.now() - enviada > 20000 ? r('sinrespuesta') : r('enviando', { malos: quitados })
  }
  function codigo(l) { return l.split(',')[0].trim() }

  // Home Depot: se deja puesta la cantidad y la persona toca el botón de la tienda.
  var puesta = false, tocado = 0, antes = ''
  function enCarrito() { var a = document.querySelector('a[href="/cart"], a[href$="homedepot.com/cart"]'); return (texto(a).match(/\d+/) || ['0'])[0] }
  function cajaDeCompra() {
    var botones = [].filter.call(document.querySelectorAll('button'), function (b) { return visible(b) && /^add to cart$/i.test(texto(b)) })
    for (var i = 0; i < botones.length; i++) {
      var e = botones[i]
      for (var n = 0; n < 6 && e; n++, e = e.parentElement) {
        var campo = [].find.call(e.querySelectorAll('input'), function (x) { return visible(x) && !/checkbox|radio|hidden|email|search/.test(x.type) && /^\d*$/.test(x.value) })
        if (campo) return { boton: botones[i], campo: campo }
      }
    }
    return botones.length === 1 ? { boton: botones[0], campo: null } : null
  }
  function homedepot(id, cantidad) {
    if (verificar()) return r('verificar')
    if (location.pathname.indexOf('/' + id) < 0) return r('otra')
    if (bloqueada()) return r('bloqueada')
    if (tocado) {
      var t = texto(document.body)
      if (/problem adding your item|unable to add|could not be added/i.test(t)) { tocado = 0; return r('rechazada') }
      if (/added to cart|item added|items? in (your )?cart|view cart|go to cart/i.test(dialogos()) || (+enCarrito() > +antes)) return r('agregada')
      return r('agregando')
    }
    var c = cajaDeCompra()
    if (!c || !viva(c.boton)) return r('cargando')
    if (!puesta) {
      puesta = true
      if (c.campo && c.campo.value !== String(cantidad)) escribir(c.campo, cantidad)
      c.boton.style.boxShadow = '0 0 0 4px #17A8E0'
      c.boton.scrollIntoView({ block: 'center' })
      document.addEventListener('click', function (ev) {
        var b = ev.target.closest && ev.target.closest('button')
        if (b && /^add to cart$/i.test(texto(b))) { antes = enCarrito(); tocado = Date.now() }
      }, true)
    }
    return r('toca', { cantidad: c.campo ? c.campo.value : '' })
  }
  function dialogos() { return [].map.call(document.querySelectorAll('[role=dialog], [aria-modal=true], [class*=drawer i], [class*=overlay i], [class*=toast i]'), function (e) { return visible(e) ? texto(e) : '' }).join(' ') }
  return { supplyhouse: supplyhouse, homedepot: homedepot }
})()
