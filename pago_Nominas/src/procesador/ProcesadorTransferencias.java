package procesador;

import java.util.Vector;

import modelo.Transferencia;

/**
 * Clase encargada de procesar las transferencias mediante hilos.
 *
 * Cada objeto de esta clase trabaja con una colección compartida de
 * transferencias y mantiene las estadísticas del hilo que lo ejecuta.
 *
 * Las transferencias se clasifican en internas y externas, se comprueba si
 * existe saldo suficiente y se escriben en el fichero correspondiente.
 */
public class ProcesadorTransferencias implements Runnable {

	private Vector<Transferencia> transferencias;
	private ProcesadorHilo estadisticas;

	public ProcesadorTransferencias(Vector<Transferencia> transferencias, ProcesadorHilo estadisticas) {
		super();
		this.transferencias = transferencias;
		this.estadisticas = estadisticas;
	}

	private Transferencia obtenerTransferencia() {
		synchronized (transferencias) {

			if (transferencias.isEmpty()) {
				return null;
			}

			return transferencias.remove(0);
		}
	}

	@Override
	public void run() {
		Transferencia transferencia;
		while ((transferencia = obtenerTransferencia()) != null) {
			double importe = transferencia.getImporte();

			estadisticas.incrementarProcesadas();
			estadisticas.sumarImporteProcesado(importe);

			boolean interna = transferencia.getCuenta().startsWith("1");
			if (interna) {
				estadisticas.incrementarInternas();
				try {
					Thread.sleep(1000);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					return;
				}
			} else {
				estadisticas.incrementarExternas();
			}
			boolean pagada = SubApProcFT.descontarSaldo(importe);
			if (pagada) {
				estadisticas.sumarImportePagado(importe);
			} else {
				estadisticas.incrementarSinSaldo();
			}
			if (!SubApProcFT.escribirTransferencia(transferencia, interna, pagada)) {
				System.out.println("Error al escribir la transferencia.");
			}
		}
	}

}
