package modelo;
/*
 * Esta clase representa una transferencia bancaria.
 * Almacena el número de cuenta y el importe de la transferencia.
 */
public class Transferencia {

		private String cuenta;
		private double importe;
		
		public Transferencia(String cuenta, double importe) {
			super();
			this.cuenta = cuenta;
			this.importe = importe;
		}

		public String getCuenta() {
			return cuenta;
		}

		public void setCuenta(String cuenta) {
			this.cuenta = cuenta;
		}

		public double getImporte() {
			return importe;
		}

		public void setImporte(double importe) {
			this.importe = importe;
		}
		
		
}
