# -*- coding: utf-8 -*-
"""
Netnafess - serveur CORBA des hopitaux, ecrit en PYTHON (omniORBpy).

Le client Java (centre de coordination) appelle ces objets comme s'ils etaient
des objets Java : c'est l'interoperabilite CORBA (meme IDL, protocole IIOP).

Lancement (dans le dossier python-hopital, environnement conda active) :
    omniidl -bpython ..\\idl\\Hopital.idl      (une seule fois : genere les stubs)
    python serveur_hopital.py
"""
import os
import sys
import threading
import time

from omniORB import CORBA
import CosNaming

# Modules generes par omniidl a partir de Hopital.idl
import hopital
import hopital__POA

# Configuration (peut etre changee par variables d'environnement)
HOTE_NOMMAGE = os.environ.get("NETNAFESS_NAMING_HOTE", "localhost")
PORT_NOMMAGE = os.environ.get("NETNAFESS_NAMING_PORT", "1050")
DOSSIER_IOR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "ior")

# Les hopitaux exposes : nom CORBA -> (nom lisible, lits libres, poches de sang)
HOPITAUX = {
    "HopitalAlShifa": ("Al-Shifa (Gaza-Ville)", 3, 12),
    "HopitalNasser": ("Nasser (Khan Younes)", 5, 8),
    "HopitalEuropeen": ("Hopital europeen (Rafah)", 2, 4),
}


class ServiceHopitalImpl(hopital__POA.ServiceHopital):
    """Implementation (servant) de l'interface IDL ServiceHopital."""

    def __init__(self, nom, lits, poches):
        self._nom = nom
        self._lits = lits
        self._poches = poches
        self._patients = []
        # omniORB traite les appels dans plusieurs threads : on protege l'etat par un verrou
        self._verrou = threading.Lock()

    def getEtat(self):
        with self._verrou:
            print("[CORBA] getEtat() sur %s : %d lit(s), %d poche(s)" % (self._nom, self._lits, self._poches))
            return hopital.EtatHopital(self._nom, self._lits, self._poches)

    def reserverLit(self, idBlesse):
        with self._verrou:
            if self._lits <= 0:
                print("[CORBA] %s : plus de lit pour %s" % (self._nom, idBlesse))
                return False
            self._lits -= 1
            self._patients.append(idBlesse)
            print("[CORBA] %s : lit reserve pour %s (reste %d)" % (self._nom, idBlesse, self._lits))
            return True


def main():
    # -ORBendPoint : on publie une adresse locale fiable (evite les soucis de cartes reseau sous Windows)
    arguments = sys.argv + [
        "-ORBInitRef", "NameService=corbaloc::%s:%s/NameService" % (HOTE_NOMMAGE, PORT_NOMMAGE),
        "-ORBendPoint", "giop:tcp:127.0.0.1:",
    ]
    orb = CORBA.ORB_init(arguments, CORBA.ORB_ID)
    poa = orb.resolve_initial_references("RootPOA")

    # Service de nommage (orbd de Java, port 1050). S'il est absent, on garde les fichiers IOR.
    annuaire = None
    try:
        objet = orb.resolve_initial_references("NameService")
        annuaire = objet._narrow(CosNaming.NamingContext)
    except CORBA.Exception as e:
        print("[CORBA] Service de nommage injoignable (%s) : fichiers IOR seulement." % e)

    os.makedirs(DOSSIER_IOR, exist_ok=True)
    for cle, (nom, lits, poches) in HOPITAUX.items():
        reference = ServiceHopitalImpl(nom, lits, poches)._this()   # active l'objet dans le RootPOA
        # 1) fichier IOR (secours)
        with open(os.path.join(DOSSIER_IOR, cle + ".ior"), "w") as fichier:
            fichier.write(orb.object_to_string(reference))
        # 2) enregistrement par nom dans le service de nommage
        if annuaire is not None:
            try:
                annuaire.rebind([CosNaming.NameComponent(cle, "")], reference)
                print("[CORBA] %s enregistre sous le nom '%s'" % (nom, cle))
            except CORBA.Exception as e:
                print("[CORBA] Enregistrement de %s impossible : %s" % (cle, e))

    poa._get_the_POAManager().activate()
    print("[CORBA] Serveur des hopitaux pret (Python). Ctrl+C pour arreter.")
    # orb.run() dans un thread : le thread principal reste libre pour capter Ctrl+C sous Windows
    threading.Thread(target=orb.run, daemon=True).start()
    try:
        while True:
            time.sleep(1)
    except KeyboardInterrupt:
        print("[CORBA] Arret.")
        orb.shutdown(False)


if __name__ == "__main__":
    main()
