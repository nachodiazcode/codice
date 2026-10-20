<?php
/**
 * Plugin Name: Códice
 * Description: Un saludo corto para el sitio.
 * Version: 1.0.0
 */

function codice_saludo($nombre) {
    return '<p class="codice-saludo">' . esc_html($nombre) . '</p>';
}
add_shortcode('codice_saludo', 'codice_saludo');
