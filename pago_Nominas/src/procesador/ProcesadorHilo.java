package procesador;

/*
 * Esta clase almacena las estadísticas de cada hilo durante el
 * procesamiento de las transferencias.
 */
public class ProcesadorHilo {

	private int transferenciasProcesadas;
	private double importeProcesado;
	private double importePagado;
	private int transferenciasInternas;
	private int transferenciasExternas;
	private int transferenciasSinSaldo;

	public ProcesadorHilo() {
		this.transferenciasProcesadas = 0;
		this.importeProcesado = 0.0;
		this.importePagado = 0.0;
		this.transferenciasInternas = 0;
		this.transferenciasExternas = 0;
		this.transferenciasSinSaldo = 0;
	}

	public int getTransferenciasProcesadas() {
		return transferenciasProcesadas;
	}

	public double getImporteProcesado() {
		return importeProcesado;
	}

	public double getImportePagado() {
		return importePagado;
	}

	public int getTransferenciasInternas() {
		return transferenciasInternas;
	}

	public int getTransferenciasExternas() {
		return transferenciasExternas;
	}

	public int getTransferenciasSinSaldo() {
		return transferenciasSinSaldo;
	}

	/*------------------------------------------------------------------------------------------*/

	public void incrementarProcesadas() {
		transferenciasProcesadas++;
	}

	public void sumarImporteProcesado(double importe) {
		importeProcesado += importe;
	}

	public void sumarImportePagado(double importe) {
		importePagado += importe;
	}

	public void incrementarInternas() {
		transferenciasInternas++;
	}

	public void incrementarExternas() {
		transferenciasExternas++;
	}

	public void incrementarSinSaldo() {
		transferenciasSinSaldo++;
	}

}
