"""
Hace el arco de The Labyrinth (techo del Nether) a partir del de The Beginning, cambiando los colores a verde.
Los end gateways pasan a bloques de luz invisibles: el plugin los usa como portal y pone particulas verdes.

Uso: python tools/portal_verde.py
"""
import gzip
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
from schem_a_nbt import read_nbt, write_nbt

DIR = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'beginning')

COLORS = {
    'minecraft:purpur_pillar': 'minecraft:verdant_froglight',
    'minecraft:red_concrete': 'minecraft:lime_concrete',
    'minecraft:black_glazed_terracotta': 'minecraft:green_glazed_terracotta',
    'minecraft:redstone_lamp': 'minecraft:verdant_froglight',
    'minecraft:redstone_block': 'minecraft:emerald_block',
    'minecraft:purpur_stairs': 'minecraft:prismarine_stairs',
    'minecraft:purpur_block': 'minecraft:prismarine',
    'minecraft:end_gateway': 'minecraft:light',
}

root = read_nbt(gzip.open(os.path.join(DIR, 'beginning_portal.nbt')).read())
for entry in root['palette'][1][1]:
    name = entry['Name'][1]
    if name in COLORS:
        entry['Name'] = (8, COLORS[name])
        # La lampara (lit) no existe en la froglight: se le pone el eje
        if name == 'minecraft:redstone_lamp':
            entry['Properties'] = (10, {'axis': (8, 'y')})
with open(os.path.join(DIR, 'labyrinth_portal.nbt'), 'wb') as f:
    f.write(write_nbt(root))
print('labyrinth_portal.nbt listo')
