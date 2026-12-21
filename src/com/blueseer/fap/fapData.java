/*
The MIT License (MIT)

Copyright (c) Terry Evans Vaughn 

All rights reserved.

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
 */
package com.blueseer.fap;

import bsmf.MainFrame;
import static bsmf.MainFrame.bslog;
import static bsmf.MainFrame.db;
import static bsmf.MainFrame.defaultDecimalSeparator;
import static bsmf.MainFrame.ds;
import static bsmf.MainFrame.pass;
import static bsmf.MainFrame.url;
import static bsmf.MainFrame.user;
import com.blueseer.fgl.fglData;
import com.blueseer.ord.ordData;
import static com.blueseer.ord.ordData.addPOSTransaction;
import com.blueseer.rcv.rcvData;
import static com.blueseer.rcv.rcvData._updateReceiverLinesByVoucher;
import static com.blueseer.rcv.rcvData.addReceiverTransaction;
import com.blueseer.shp.shpData;
import static com.blueseer.shp.shpData.confirmShipperTransaction;
import com.blueseer.utl.BlueSeerUtils;
import static com.blueseer.utl.BlueSeerUtils.ConvertIntToYesNo;
import static com.blueseer.utl.BlueSeerUtils.bsFormatDouble;
import static com.blueseer.utl.BlueSeerUtils.bsNumber;
import static com.blueseer.utl.BlueSeerUtils.bsParseDouble;
import static com.blueseer.utl.BlueSeerUtils.bsParseInt;
import static com.blueseer.utl.BlueSeerUtils.currformat;
import static com.blueseer.utl.BlueSeerUtils.currformatDouble;
import static com.blueseer.utl.BlueSeerUtils.currformatDoubleUS;
import static com.blueseer.utl.BlueSeerUtils.getMessageTag;
import static com.blueseer.utl.BlueSeerUtils.jsonToArrayListStringArray;
import static com.blueseer.utl.BlueSeerUtils.jsonToDouble;
import static com.blueseer.utl.BlueSeerUtils.jsonToStringArray;
import static com.blueseer.utl.BlueSeerUtils.parseDate;
import static com.blueseer.utl.BlueSeerUtils.sendServerPost;
import static com.blueseer.utl.BlueSeerUtils.setDateDB;
import static com.blueseer.utl.BlueSeerUtils.setDateFormatNull;
import com.blueseer.utl.OVData;
import com.blueseer.vdr.venData;
import static com.blueseer.vdr.venData.getVendInfo;
import static com.blueseer.vdr.venData.getVendMstr;
import com.blueseer.vdr.venData.vd_mstr;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import javax.swing.JTable;
import org.json.JSONArray;

/**
 *
 * @author terryva
 */
public class fapData {
    
    public static String[] apCheckRunTransaction(JTable mytable, int batchid, String basecurr, int checknbr, Date effdate, String ctype) {
        String[] m = new String[2];
        Connection bscon = null;
        PreparedStatement ps = null;
        ResultSet res = null;
        java.util.Date now = new java.util.Date();
        
        try { 
            if (ds != null) {
              bscon = ds.getConnection();
            } else {
              bscon = DriverManager.getConnection(url + db, user, pass);  
            }
            bscon.setAutoCommit(false);
            // lets loop through the JTable with the vouchers to pay
            for (int i = 0 ; i < mytable.getRowCount(); i++) {
                apd_mstr x = new apd_mstr(null, 
                String.valueOf(batchid),
                mytable.getValueAt(i,0).toString(),
                mytable.getValueAt(i,2).toString(),
                mytable.getValueAt(i,3).toString(),
                String.valueOf(checknbr),  // check nbr 
                bsParseDouble(mytable.getValueAt(i, 6).toString().replace(defaultDecimalSeparator, '.'))
                );
                _addAPDMstr(x, bscon);  
            }
            // now retrieves the records just inserted into apd_mstr and group by vendor, site, currency
            ArrayList<String[]> ap = _getUniqueAPRecords(String.valueOf(batchid), basecurr, bscon);
            
            for (String[] s : ap) {
                String[] vendinfo = venData.getVendInfo(s[0]);
                ap_mstr x = new ap_mstr(null,
                "", //ap_id
                s[0], // ap_vend, 
                String.valueOf(checknbr), // ap_nbr
                bsParseDouble(s[3]), // ap_amt
                bsParseDouble(s[4]), // ap_base_amt,  String ap_entdate, String ap_duedate,
                setDateFormatNull(effdate), // ap_effdate
                setDateFormatNull(now), // ap_entdate
                setDateFormatNull(now), // ap_duedate        
                "C", // ap_type
                "", //ap_rmks
                "", //ap_ref
                vendinfo[5], //ap_terms
                vendinfo[1], //ap_acct
                vendinfo[2], //ap_cc
                "0", //ap_applied
                "", //ap_status
                vendinfo[4], //ap_bank
                s[2], //ap_curr
                basecurr, //ap_base_curr
                String.valueOf(checknbr), //ap_check
                String.valueOf(batchid), //ap_batch
                s[1], //ap_site
                "", // subtype
                "", // entrytype
                "1", // approved
                "", // approver
                0,
                0,
                "" // paymethod
                );
                
                
                
                _addAPMstr(x, bscon);
                // increment each check nbr per record
                    checknbr++;
            }
            
            // ok....got apd_mstr and ap_mstr set for checkrun...now write transactions to GL
            fglData._glEntryFromCheckRun(batchid, effdate, ctype, bscon);  

            // ok...now lets close out the vouchers we just paid
            APCheckRunUpdateVouchers(batchid, bscon);
            
            // now commit
            bscon.commit();
            m = new String[] {BlueSeerUtils.SuccessBit, BlueSeerUtils.addRecordSuccess};
        } catch (SQLException s) {
             MainFrame.bslog(s);
             try {
                 bscon.rollback();
                 m = new String[] {BlueSeerUtils.ErrorBit, BlueSeerUtils.addRecordError};
             } catch (SQLException rb) {
                 MainFrame.bslog(rb);
             }
        } finally {
            if (res != null) {
                try {
                    res.close();
                } catch (SQLException ex) {
                    MainFrame.bslog(ex);
                }
            }
            if (ps != null) {
                try {
                    ps.close();
                } catch (SQLException ex) {
                    MainFrame.bslog(ex);
                }
            }
            if (bscon != null) {
                try {
                    bscon.setAutoCommit(true);
                    bscon.close();
                } catch (SQLException ex) {
                    MainFrame.bslog(ex);
                }
            }
        }
    return m;
    }
    
    public static String[] VouchAndPayTransactionOld(String ctype, ArrayList<vod_mstr> vod, ap_mstr ap, boolean Void) {
        
        if (bsmf.MainFrame.remoteDB && ! bsmf.MainFrame.isSSHConnected) {
            ArrayList<String[]> list = new ArrayList<String[]>();
            list.add(new String[]{"id","VouchAndPayTransaction"});
            ObjectMapper objectMapper = new ObjectMapper();
            try {
                String jsonString = ctype;
                jsonString = jsonString + "=_=" + objectMapper.writeValueAsString(vod);
                jsonString = jsonString + "=_=" + objectMapper.writeValueAsString(ap);
                jsonString = jsonString + "=_=" + objectMapper.writeValueAsString(Void);
                return jsonToStringArray(sendServerPost(list, jsonString, null, "dataServFAP"));
            } catch (IOException ex) {
                bslog(ex);
                return new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())};
            }
        }
        
        String[] m = new String[2];
        Connection bscon = null;
        PreparedStatement ps = null;
        ResultSet res = null;
        java.util.Date now = new java.util.Date();
        int batchid = 0;
        try { 
            if (ds != null) {
              bscon = ds.getConnection();
            } else {
              bscon = DriverManager.getConnection(url + db, user, pass);  
            }
            bscon.setAutoCommit(false);
             batchid = OVData.getNextNbr("batch", bscon);
             _addAPMstr(ap, bscon);  
            for (vod_mstr z : vod) {
                _addVODMstr(z, bscon);
            }
                // the apd_mstr record holds vouchers to be paid
                // in the case of a single expense transaction, the apd_mstr is equivalent to ap_mstr type=V (vouchered)
                // this apd_mstr will be scanned and a new ap_mstr created with type=E (payment)
                apd_mstr z = new apd_mstr(null, 
                String.valueOf(batchid),
                ap.ap_vend,
                ap.ap_nbr,
                ap.ap_nbr,
                ap.ap_check,  // check nbr ...blank in this case
                ap.ap_amt
                );
                _addAPDMstr(z, bscon);  
          
          
                // now for the expense side of the ap_mstr to close the ap voucher side
                ap_mstr x = new ap_mstr(null, 
                "", //ap_id
                ap.ap_vend, // ap_vend, 
                ap.ap_nbr, // ap_nbr
                ap.ap_amt, // ap_amt
                ap.ap_base_amt, 
                ap.ap_effdate,
                ap.ap_entdate,
                ap.ap_duedate, // ap_duedate        
                "E", // ap_type
                ap.ap_rmks, //ap_rmks
                ap.ap_ref, //ap_ref
                ap.ap_terms, //ap_terms
                ap.ap_acct, //ap_acct
                ap.ap_cc, //ap_cc
                "0", //ap_applied
                "c", //ap_status
                ap.ap_bank, //ap_bank
                ap.ap_curr, //ap_curr
                ap.ap_base_curr, //ap_base_curr
                String.valueOf(batchid), //ap_check 
                String.valueOf(batchid), //ap_batch
                ap.ap_site, //ap_site
                ap.ap_subtype,
                ap.ap_entrytype,
                ap.ap_approved,
                ap.ap_approver,
                0,
                0,
                ap.ap_paymethod
                ); 
                _addAPMstr(x, bscon); // add AP Type E payment
            
            
            if (ctype.equals("AP-Expense")) {
                fglData._glEntryFromVoucherExpense(ap.ap_nbr, parseDate(ap.ap_effdate), bscon, Void, ctype); // aptype=V
                fglData._glEntryFromCheckRun(batchid, parseDate(ap.ap_effdate), ctype, bscon); //aptype=E
            }
            if (ctype.equals("AP-Cash-Purch")) {
                fglData._glEntryFromCashTranBuy(ap.ap_nbr, parseDate(ap.ap_effdate), ctype, bscon);
            }
            if (ctype.equals("AP-Cash")) {
                fglData._glEntryFromVoucherExpense(ap.ap_nbr, parseDate(ap.ap_effdate),  bscon, Void, ctype);
                fglData._glEntryFromCheckRun(batchid, parseDate(ap.ap_effdate), ctype, bscon); //aptype=E
            }
            if (ctype.equals("AP-Vendor")) {
                fglData._glEntryFromCheckRun(batchid, parseDate(ap.ap_effdate), ctype, bscon);
            }
            
            
            // ok...now lets close out the vouchers we just paid
            _APCheckRunUpdateVouchers(batchid, bscon);
            
            // now commit
            bscon.commit();
            m = new String[] {BlueSeerUtils.SuccessBit, BlueSeerUtils.addRecordSuccess};
        } catch (SQLException s) {
             MainFrame.bslog(s);
             try {
                 bscon.rollback();
                 m = new String[] {BlueSeerUtils.ErrorBit, BlueSeerUtils.addRecordError};
             } catch (SQLException rb) {
                 MainFrame.bslog(rb);
             }
        } finally {
            if (res != null) {
                try {
                    res.close();
                } catch (SQLException ex) {
                    MainFrame.bslog(ex);
                }
            }
            if (ps != null) {
                try {
                    ps.close();
                } catch (SQLException ex) {
                    MainFrame.bslog(ex);
                }
            }
            if (bscon != null) {
                try {
                    bscon.setAutoCommit(true);
                    bscon.close();
                } catch (SQLException ex) {
                    MainFrame.bslog(ex);
                }
            }
        }
    return m;
    }
    
    public static String[] VouchAndPayTransaction(String ctype, ArrayList<vod_mstr> vod, ap_mstr ap, boolean Void) {

    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "VouchAndPayTransaction"});
        ObjectMapper objectMapper = new ObjectMapper();
        try {
            String jsonString = ctype
                    + "=_=" + objectMapper.writeValueAsString(vod)
                    + "=_=" + objectMapper.writeValueAsString(ap)
                    + "=_=" + objectMapper.writeValueAsString(Void);
            return jsonToStringArray(sendServerPost(list, jsonString, null, "dataServFAP"));
        } catch (IOException ex) {
            bslog(ex);
            return new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())};
        }
    }

    String[] m = new String[]{BlueSeerUtils.ErrorBit, BlueSeerUtils.addRecordError};

    try (Connection bscon = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass)) {

        bscon.setAutoCommit(false);

        try {
            int batchid = OVData.getNextNbr("batch", bscon);
            _addAPMstr(ap, bscon);

            for (vod_mstr z : vod) {
                _addVODMstr(z, bscon);
            }

            // the apd_mstr record holds vouchers to be paid
            // in the case of a single expense transaction, the apd_mstr is equivalent to ap_mstr type=V (vouchered)
            // this apd_mstr will be scanned and a new ap_mstr created with type=E (payment)
            apd_mstr z = new apd_mstr(
                    null,
                    String.valueOf(batchid),
                    ap.ap_vend,
                    ap.ap_nbr,
                    ap.ap_nbr,
                    ap.ap_check, // check nbr ...blank in this case
                    ap.ap_amt
            );
            _addAPDMstr(z, bscon);

            // now for the expense side of the ap_mstr to close the ap voucher side
            ap_mstr x = new ap_mstr(
                    null,
                    "", // ap_id
                    ap.ap_vend, // ap_vend
                    ap.ap_nbr, // ap_nbr
                    ap.ap_amt, // ap_amt
                    ap.ap_base_amt,
                    ap.ap_effdate,
                    ap.ap_entdate,
                    ap.ap_duedate, // ap_duedate        
                    "E", // ap_type
                    ap.ap_rmks, // ap_rmks
                    ap.ap_ref, // ap_ref
                    ap.ap_terms, // ap_terms
                    ap.ap_acct, // ap_acct
                    ap.ap_cc, // ap_cc
                    "0", // ap_applied
                    "c", // ap_status
                    ap.ap_bank, // ap_bank
                    ap.ap_curr, // ap_curr
                    ap.ap_base_curr, // ap_base_curr
                    String.valueOf(batchid), // ap_check 
                    String.valueOf(batchid), // ap_batch
                    ap.ap_site, // ap_site
                    ap.ap_subtype,
                    ap.ap_entrytype,
                    ap.ap_approved,
                    ap.ap_approver,
                    0,
                    0,
                    ap.ap_paymethod
            );
            _addAPMstr(x, bscon); // add AP Type E payment

            switch (ctype) {
                case "AP-Expense":
                case "AP-Cash":
                    fglData._glEntryFromVoucherExpense(ap.ap_nbr, parseDate(ap.ap_effdate), bscon, Void, ctype); // aptype=V
                    fglData._glEntryFromCheckRun(batchid, parseDate(ap.ap_effdate), ctype, bscon); // aptype=E
                    break;
                case "AP-Cash-Purch":
                    fglData._glEntryFromCashTranBuy(ap.ap_nbr, parseDate(ap.ap_effdate), ctype, bscon);
                    break;
                case "AP-Vendor":
                    fglData._glEntryFromCheckRun(batchid, parseDate(ap.ap_effdate), ctype, bscon);
                    break;
            }

            // ok...now lets close out the vouchers we just paid
            _APCheckRunUpdateVouchers(batchid, bscon);

            // now commit
            bscon.commit();
            m = new String[]{BlueSeerUtils.SuccessBit, BlueSeerUtils.addRecordSuccess};

        } catch (SQLException s) {
            MainFrame.bslog(s);
            try {
                bscon.rollback();
            } catch (SQLException rb) {
                MainFrame.bslog(rb);
            }
        } finally {
            // Reset auto-commit before the outer try-with-resources closes/returns the connection to the pool
            try {
                bscon.setAutoCommit(true);
            } catch (SQLException ex) {
                MainFrame.bslog(ex);
            }
        }

    } catch (SQLException ex) {
        MainFrame.bslog(ex);
    }

    return m;
    }

    
    public static String[] _VouchAndPayTransaction(int batchid, String ctype, Connection bscon, ArrayList<vod_mstr> vod, ap_mstr ap, boolean Void) throws SQLException {
        String[] m = new String[2];
       
        PreparedStatement ps = null;
        ResultSet res = null;
        java.util.Date now = new java.util.Date();
       
             _addAPMstr(ap, bscon);  
            for (vod_mstr z : vod) {
                _addVODMstr(z, bscon);
            }
                // the apd_mstr record holds vouchers to be paid
                // in the case of a single expense transaction, the apd_mstr is equivalent to ap_mstr type=V (vouchered)
                // this apd_mstr will be scanned and a new ap_mstr created with type=E (payment)
                apd_mstr z = new apd_mstr(null, 
                String.valueOf(batchid),
                ap.ap_vend,
                ap.ap_nbr,
                ap.ap_nbr,
                ap.ap_check,  // check nbr ...blank in this case
                ap.ap_amt
                );
                _addAPDMstr(z, bscon);  
          
          
                // now for the expense side of the ap_mstr to close the ap voucher side
                ap_mstr x = new ap_mstr(null, 
                "", //ap_id
                ap.ap_vend, // ap_vend, 
                ap.ap_nbr, // ap_nbr
                ap.ap_amt, // ap_amt
                ap.ap_base_amt, 
                ap.ap_effdate,
                ap.ap_entdate,
                ap.ap_duedate, // ap_duedate        
                "E", // ap_type
                ap.ap_rmks, //ap_rmks
                ap.ap_ref, //ap_ref
                ap.ap_terms, //ap_terms
                ap.ap_acct, //ap_acct
                ap.ap_cc, //ap_cc
                "0", //ap_applied
                "c", //ap_status
                ap.ap_bank, //ap_bank
                ap.ap_curr, //ap_curr
                ap.ap_base_curr, //ap_base_curr
                String.valueOf(batchid), //ap_check 
                String.valueOf(batchid), //ap_batch
                ap.ap_site, //ap_site
                ap.ap_subtype,
                ap.ap_entrytype,
                ap.ap_approved,
                ap.ap_approver,
                0,
                0,
                ap.ap_paymethod
                ); 
                _addAPMstr(x, bscon); // add AP Type E payment
            
            if (ctype.equals("AP-Expense")) {
                fglData._glEntryFromVoucherExpense(ap.ap_nbr, parseDate(ap.ap_effdate), bscon, Void, ctype); // aptype=V
                fglData._glEntryFromCheckRun(batchid, parseDate(ap.ap_effdate), ctype, bscon); //aptype=E
            }
            if (ctype.equals("AP-Cash-Purch")) {
                fglData._glEntryFromCashTranBuy(ap.ap_nbr, parseDate(ap.ap_effdate), ctype, bscon);
            }
            if (ctype.equals("AP-Cash")) {
                fglData._glEntryFromVoucherExpense(ap.ap_nbr, parseDate(ap.ap_effdate),  bscon, Void, ctype);
                fglData._glEntryFromCheckRun(batchid, parseDate(ap.ap_effdate), ctype, bscon); //aptype=E
            }
            if (ctype.equals("AP-Vendor")) {
                fglData._glEntryFromCheckRun(batchid, parseDate(ap.ap_effdate), ctype, bscon);
            }
            
            
            // ok...now lets close out the vouchers we just paid
            _APCheckRunUpdateVouchers(batchid, bscon);
            
         
            m = new String[] {BlueSeerUtils.SuccessBit, BlueSeerUtils.addRecordSuccess};
       
    return m;
    }
    
    public static VoucherAP getAPVoucherSet(String[] x ) {
        VoucherAP r = null;
        String[] m = new String[2];
        
        if (bsmf.MainFrame.remoteDB && ! bsmf.MainFrame.isSSHConnected) {
            ArrayList<String[]> list = new ArrayList<String[]>();
            list.add(new String[]{"id", "getAPVoucherSet"});
            list.add(new String[]{"param1",  x[0]});
            ObjectMapper objectMapper = new ObjectMapper();
            try {
                String returnstring = sendServerPost(list, "", null, "dataServFAP");
                r = objectMapper.readValue(returnstring, VoucherAP.class); 
                return r;
            } catch (IOException ex) {
                bslog(ex);
                return null;
            }
        }
        
        Connection bscon = null;
        PreparedStatement ps = null;
        ResultSet res = null;
        try { 
            
            if (ds != null) {
              bscon = ds.getConnection();
            } else {
              bscon = DriverManager.getConnection(url + db, user, pass);  
            }
            
            ap_mstr ap = _getAPMstr(x, bscon);
            ArrayList<vod_mstr> vod = _getVodMstr(x, bscon);
            
            m = new String[] {BlueSeerUtils.SuccessBit, BlueSeerUtils.getRecordSuccess};
            r = new VoucherAP(m, ap, vod);
            
        } catch (SQLException s) {
             MainFrame.bslog(s);
             m = new String[] {BlueSeerUtils.ErrorBit, BlueSeerUtils.getRecordError};
             r = new VoucherAP(m);
        } finally {
            if (res != null) {
                try {
                    res.close();
                } catch (SQLException ex) {
                    MainFrame.bslog(ex);
                }
            }
            if (ps != null) {
                try {
                    ps.close();
                } catch (SQLException ex) {
                    MainFrame.bslog(ex);
                }
            }
            if (bscon != null) {
                try {
                    bscon.close();
                } catch (SQLException ex) {
                    MainFrame.bslog(ex);
                }
            }
        }
    return r;
    }
    
    
    public static String[] VoucherTransaction(String ctype, ArrayList<vod_mstr> vod, ap_mstr ap, boolean Void) {

    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "VoucherTransaction"});
        ObjectMapper objectMapper = new ObjectMapper();
        try {
            String jsonString = ctype
                    + "=_=" + objectMapper.writeValueAsString(vod)
                    + "=_=" + objectMapper.writeValueAsString(ap)
                    + "=_=" + objectMapper.writeValueAsString(Void);
            return jsonToStringArray(sendServerPost(list, jsonString, null, "dataServFAP"));
        } catch (IOException ex) {
            bslog(ex);
            return new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())};
        }
    }

    String[] m = new String[]{BlueSeerUtils.ErrorBit, BlueSeerUtils.addRecordError};

    try (Connection bscon = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass)) {

        bscon.setAutoCommit(false);

        try {
            if (!Void) {
                _addAPMstr(ap, bscon);
                for (vod_mstr z : vod) {
                    _addVODMstr(z, bscon);
                }
            }

            // update receiver lines
            for (vod_mstr z : vod) {
                _updateReceiverLinesByVoucher(z, ctype, Void, bscon);
            }

            // gl entries
            if ("Receipt".equals(ctype)) {
                fglData._glEntryFromVoucher(ap, bscon, Void);
            } else {
                fglData._glEntryFromVoucherExpense(ap.ap_nbr(), parseDate(ap.ap_effdate()), bscon, Void, "RCT-VOUCH");
            }

            // now commit
            bscon.commit();
            m = new String[]{BlueSeerUtils.SuccessBit, BlueSeerUtils.addRecordSuccess};

        } catch (SQLException s) {
            MainFrame.bslog(s);
            try {
                bscon.rollback();
            } catch (SQLException rb) {
                MainFrame.bslog(rb);
            }
        } finally {
            // Reset auto-commit before the outer try-with-resources returns/closes the connection
            try {
                bscon.setAutoCommit(true);
            } catch (SQLException ex) {
                MainFrame.bslog(ex);
            }
        }

    } catch (SQLException ex) {
        MainFrame.bslog(ex);
    }

    return m;
}
 
    public static String[] _VoucherTransaction(int batchid, String ctype, Connection bscon, ArrayList<vod_mstr> vod, ap_mstr ap, boolean Void) throws SQLException {
        if (!Void) {
            _addAPMstr(ap, bscon);
            for (vod_mstr z : vod) {
                _addVODMstr(z, bscon);
            }
        }

        if ("Receipt".equals(ctype)) {
            fglData._glEntryFromVoucher(ap, bscon, Void);
        } else {
            fglData._glEntryFromVoucherExpense(ap.ap_nbr, parseDate(ap.ap_effdate), bscon, Void, "RCT-VOUCH");
        }

        return new String[]{BlueSeerUtils.SuccessBit, BlueSeerUtils.addRecordSuccess};
    }

    public static String[] APExpense(int batchid, String basecurr, Date effdate, int checknbr, String voucher, String invoice, String vend, double amount, String ctype) {
    String[] m = new String[]{BlueSeerUtils.ErrorBit, BlueSeerUtils.addRecordError};
    java.util.Date now = new java.util.Date();
    String[] vendinfo = venData.getVendInfo(vend);

    try (Connection bscon = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass)) {

        bscon.setAutoCommit(false);

        try {
            apd_mstr z = new apd_mstr(
                    null,
                    String.valueOf(batchid),
                    vend,
                    voucher,
                    invoice,
                    "", // check nbr ...blank in this case
                    amount
            );
            _addAPDMstr(z, bscon);

            // now retrieves the records just inserted into apd_mstr and group by vendor, site, currency
            ArrayList<String[]> ap = _getUniqueAPRecords(String.valueOf(batchid), basecurr, bscon);
            for (String[] s : ap) {
                ap_mstr x = new ap_mstr(
                        null,
                        "", // ap_id
                        s[0], // ap_vend
                        String.valueOf(checknbr), // ap_nbr
                        bsParseDouble(s[3]), // ap_amt
                        bsParseDouble(s[4]), // ap_base_amt
                        setDateDB(effdate), // ap_effdate
                        setDateDB(now), // ap_entdate
                        "", // ap_duedate        
                        "E", // ap_type
                        "", // ap_rmks
                        voucher, // ap_ref
                        vendinfo[5], // ap_terms
                        vendinfo[1], // ap_acct
                        vendinfo[2], // ap_cc
                        "", // ap_applied
                        "", // ap_status
                        vendinfo[4], // ap_bank
                        s[2], // ap_curr
                        basecurr, // ap_base_curr
                        "", // ap_check
                        String.valueOf(batchid), // ap_batch
                        s[1], // ap_site
                        "Expense",
                        "manual",
                        "1",
                        "",
                        0,
                        0,
                        "" // ap_paymethod
                );
                _addAPMstr(x, bscon);
                // increment each check nbr per record
                checknbr++;
            }

            switch (ctype) {
                case "AP-Expense":
                case "AP-Cash": // Misc Expense from CashClass
                    fglData._glEntryFromVoucherExpense(voucher, effdate, bscon, false, ctype);
                    break;
                case "AP-Cash-Purch":
                    fglData._glEntryFromCashTranBuy(voucher, effdate, ctype, bscon);
                    break;
                case "AP-Vendor":
                    fglData._glEntryFromCheckRun(batchid, effdate, ctype, bscon);
                    break;
            }

            // ok...now lets close out the vouchers we just paid
            APCheckRunUpdateVouchers(batchid, bscon);

            // now commit
            bscon.commit();
            m = new String[]{BlueSeerUtils.SuccessBit, BlueSeerUtils.addRecordSuccess};

        } catch (SQLException s) {
            MainFrame.bslog(s);
            try {
                bscon.rollback();
            } catch (SQLException rb) {
                MainFrame.bslog(rb);
            }
        } finally {
            // Reset auto-commit before the outer try-with-resources returns/closes the connection
            try {
                bscon.setAutoCommit(true);
            } catch (SQLException ex) {
                MainFrame.bslog(ex);
            }
        }

    } catch (SQLException ex) {
        MainFrame.bslog(ex);
    }

    return m;
}

    
    private static int _addAPDMstr(apd_mstr x, Connection con) throws SQLException {
    int rows = 0;
    String sqlSelect = "SELECT 1 FROM apd_mstr WHERE apd_batch = ? AND apd_nbr = ?";
    String sqlInsert = "INSERT INTO apd_mstr (apd_batch, apd_vend, apd_nbr, apd_ref, apd_check, apd_voamt) "
                     + "VALUES (?, ?, ?, ?, ?, ?)";

    try (PreparedStatement selectPs = con.prepareStatement(sqlSelect)) {
        selectPs.setString(1, x.apd_batch);
        selectPs.setString(2, x.apd_nbr);

        try (ResultSet res = selectPs.executeQuery()) {
            if (!res.next()) {
                try (PreparedStatement insertPs = con.prepareStatement(sqlInsert)) {
                    insertPs.setString(1, x.apd_batch);
                    insertPs.setString(2, x.apd_vend);
                    insertPs.setString(3, x.apd_nbr);
                    insertPs.setString(4, x.apd_ref);
                    insertPs.setString(5, x.apd_check);
                    insertPs.setDouble(6, x.apd_voamt);
                    rows = insertPs.executeUpdate();
                }
            }
        }
    }
    return rows;
}

    public static int _addVODMstr(vod_mstr x, Connection con) throws SQLException {
    int rows = 0;
    String sqlSelect = "SELECT 1 FROM vod_mstr WHERE vod_id = ? AND vod_rvdid = ? AND vod_rvdline = ?";
    String sqlInsert = "INSERT INTO vod_mstr (vod_id, vod_rvdid, vod_rvdline, vod_item, vod_qty, vod_voprice, vod_date, vod_vend, "
                     + "vod_invoice, vod_expense_acct, vod_expense_cc, vod_po, vod_poline, vod_approved) "
                     + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    try (PreparedStatement selectPs = con.prepareStatement(sqlSelect)) {
        selectPs.setString(1, x.vod_id);
        selectPs.setString(2, x.vod_rvdid);
        selectPs.setInt(3, x.vod_rvdline);

        try (ResultSet res = selectPs.executeQuery()) {
            if (!res.next()) {
                try (PreparedStatement insertPs = con.prepareStatement(sqlInsert)) {
                    insertPs.setString(1, x.vod_id);
                    insertPs.setString(2, x.vod_rvdid);
                    insertPs.setInt(3, x.vod_rvdline);
                    insertPs.setString(4, x.vod_item);
                    insertPs.setDouble(5, x.vod_qty);
                    insertPs.setDouble(6, x.vod_voprice);
                    insertPs.setString(7, x.vod_date);
                    insertPs.setString(8, x.vod_vend);
                    insertPs.setString(9, x.vod_invoice);
                    insertPs.setString(10, x.vod_expense_acct);
                    insertPs.setString(11, x.vod_expense_cc);
                    insertPs.setString(12, x.vod_po);
                    insertPs.setInt(13, x.vod_poline);
                    insertPs.setString(14, x.vod_approved);
                    rows = insertPs.executeUpdate();
                }
            }
        }
    }
    return rows;
    }

    
    public static int _addAPMstr(ap_mstr x, Connection con) throws SQLException {
        int rows = 0;
        String sqlSelect = "select * from ap_mstr where ap_batch = ? and ap_nbr = ? and ap_type = ?";
        String sqlInsert = "insert into ap_mstr (ap_vend, ap_nbr, " +
        "ap_amt, ap_base_amt, ap_effdate, ap_entdate, ap_duedate, " +
        "ap_type, ap_rmks, ap_ref, ap_terms, ap_acct, " +
        "ap_cc, ap_applied, ap_status, ap_bank, ap_curr, " +
        "ap_base_curr, ap_check, ap_batch, ap_site, ap_subtype, ap_entrytype, ap_approved, ap_approver, " +
        "ap_amt_tax, ap_amt_sac, ap_paymethod ) "
                        + " values (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?); "; 
       
        try (PreparedStatement psSelect = con.prepareStatement(sqlSelect)) {
            psSelect.setString(1, x.ap_batch);
            psSelect.setString(2, x.ap_nbr);
            psSelect.setString(3, x.ap_type);

            try (ResultSet res = psSelect.executeQuery()) {
                if (!res.isBeforeFirst()) {
                    try (PreparedStatement psInsert = con.prepareStatement(sqlInsert)) {
                        psInsert.setString(1, x.ap_vend);
                        psInsert.setString(2, x.ap_nbr);
                        psInsert.setDouble(3, x.ap_amt);
                        psInsert.setDouble(4, x.ap_base_amt);
                        psInsert.setString(5, x.ap_effdate);
                        psInsert.setString(6, x.ap_entdate);
                        psInsert.setString(7, x.ap_duedate);
                        psInsert.setString(8, x.ap_type);
                        psInsert.setString(9, x.ap_rmks);
                        psInsert.setString(10, x.ap_ref);
                        psInsert.setString(11, x.ap_terms);
                        psInsert.setString(12, x.ap_acct);
                        psInsert.setString(13, x.ap_cc);
                        psInsert.setString(14, x.ap_applied);
                        psInsert.setString(15, x.ap_status);
                        psInsert.setString(16, x.ap_bank);
                        psInsert.setString(17, x.ap_curr);
                        psInsert.setString(18, x.ap_base_curr);
                        psInsert.setString(19, x.ap_check);
                        psInsert.setString(20, x.ap_batch);
                        psInsert.setString(21, x.ap_site);
                        psInsert.setString(22, x.ap_subtype);
                        psInsert.setString(23, x.ap_entrytype);
                        psInsert.setString(24, x.ap_approved);
                        psInsert.setString(25, x.ap_approver);
                        psInsert.setDouble(26, x.ap_amt_tax);
                        psInsert.setDouble(27, x.ap_amt_sac);
                        psInsert.setString(28, x.ap_paymethod);

                        rows = psInsert.executeUpdate();
                    }
                }
            }
        }
          
        return rows;
    }
    
    private static ap_mstr _getAPMstr(String[] x, Connection con) throws SQLException {
    String sqlSelect = "SELECT * FROM ap_mstr WHERE ap_nbr = ?";

    try (PreparedStatement ps = con.prepareStatement(sqlSelect)) {
        ps.setString(1, x[0]);

        try (ResultSet res = ps.executeQuery()) {
            if (res.next()) {
                String[] m = new String[]{BlueSeerUtils.SuccessBit, BlueSeerUtils.getRecordSuccess};
                return new ap_mstr(
                    m,
                    res.getString("ap_id"),
                    res.getString("ap_vend"),
                    res.getString("ap_nbr"),
                    res.getDouble("ap_amt"),
                    res.getDouble("ap_base_amt"),
                    res.getString("ap_effdate"),
                    res.getString("ap_entdate"),
                    res.getString("ap_duedate"),
                    res.getString("ap_type"),
                    res.getString("ap_rmks"),
                    res.getString("ap_ref"),
                    res.getString("ap_terms"),
                    res.getString("ap_acct"),
                    res.getString("ap_cc"),
                    res.getString("ap_applied"),
                    res.getString("ap_status"),
                    res.getString("ap_bank"),
                    res.getString("ap_curr"),
                    res.getString("ap_base_curr"),
                    res.getString("ap_check"),
                    res.getString("ap_batch"),
                    res.getString("ap_site"),
                    res.getString("ap_subtype"),
                    res.getString("ap_entrytype"),
                    res.getString("ap_approved"),
                    res.getString("ap_approver"),
                    res.getDouble("ap_amt_tax"),
                    res.getDouble("ap_amt_sac"),
                    res.getString("ap_paymethod")
                );
            } else {
                String[] m = new String[]{BlueSeerUtils.ErrorBit, BlueSeerUtils.getRecordError};
                return new ap_mstr(m);
            }
        }
    }
}

    public static ArrayList<vod_mstr> _getVodMstr(String[] x, Connection con) throws SQLException {
    ArrayList<vod_mstr> list = new ArrayList<>();
    String sqlSelect = "SELECT * FROM vod_mstr WHERE vod_id = ?";

    try (PreparedStatement ps = con.prepareStatement(sqlSelect)) {
        ps.setString(1, x[0]);

        try (ResultSet res = ps.executeQuery()) {
            while (res.next()) {
                String[] m = new String[]{BlueSeerUtils.SuccessBit, BlueSeerUtils.getRecordSuccess};
                vod_mstr r = new vod_mstr(
                    m,
                    res.getString("vod_id"),
                    res.getString("vod_rvdid"),
                    res.getInt("vod_rvdline"),
                    res.getString("vod_item"),
                    res.getDouble("vod_qty"),
                    res.getDouble("vod_voprice"),
                    res.getString("vod_date"),
                    res.getString("vod_vend"),
                    res.getString("vod_invoice"),
                    res.getString("vod_expense_acct"),
                    res.getString("vod_expense_cc"),
                    res.getString("vod_po"),
                    res.getInt("vod_poline"),
                    res.getString("vod_approved")
                );
                list.add(r);
            }
        }
    }
    return list;
}

    private static ArrayList<String[]> _getUniqueAPRecords(String batchid, String basecurr, Connection con) throws SQLException {
    ArrayList<String[]> list = new ArrayList<>(); // vend, site, currency, amount, baseamount
    String sqlSelect = "SELECT ap_site, ap_curr, apd_vend, SUM(apd_voamt) AS sum FROM apd_mstr "
                     + "INNER JOIN ap_mstr ON ap_nbr = apd_nbr "
                     + "WHERE apd_batch = ? "
                     + "GROUP BY apd_vend, ap_site, ap_curr ORDER BY apd_vend";

    try (PreparedStatement ps = con.prepareStatement(sqlSelect)) {
        ps.setString(1, batchid);

        try (ResultSet res = ps.executeQuery()) {
            while (res.next()) {
                String apCurr = res.getString("ap_curr");
                double sum = res.getDouble("sum");
                double sumbase = basecurr.equalsIgnoreCase(apCurr)
                        ? sum
                        : OVData.getExchangeBaseValue(basecurr, apCurr, sum);

                String[] s = new String[]{
                    res.getString("apd_vend"),
                    res.getString("ap_site"),
                    apCurr,
                    String.valueOf(sum),
                    String.valueOf(sumbase)
                };
                list.add(s);
            }
        }
    }
    return list;
}

     
    public static String[] addExpMstr(exp_mstr x) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "addExpMstr"});
        ObjectMapper objectMapper = new ObjectMapper();
        try {
            String jsonString = objectMapper.writeValueAsString(x);
            return jsonToStringArray(sendServerPost(list, jsonString, null, "dataServFAP"));
        } catch (IOException ex) {
            bslog(ex);
            return new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())};
        }
    }

    String[] m;
    String sqlSelect = "SELECT 1 FROM exp_mstr WHERE exp_id = ?";
    String sqlInsert = "INSERT INTO exp_mstr ("
                     + "exp_id, exp_site, exp_entity, exp_name, "
                     + "exp_acct, exp_cc, exp_createdate, exp_changedate, exp_userid, "
                     + "exp_desc, exp_ref, exp_amt, exp_active"
                     + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sqlSelect)) {

        ps.setString(1, x.exp_id);

        boolean exists;
        try (ResultSet res = ps.executeQuery()) {
            exists = res.next();
        }

        if (!exists) {
            try (PreparedStatement psi = con.prepareStatement(sqlInsert)) {
                psi.setString(1, x.exp_id);
                psi.setString(2, x.exp_site);
                psi.setString(3, x.exp_entity);
                psi.setString(4, x.exp_name);
                psi.setString(5, x.exp_acct);
                psi.setString(6, x.exp_cc);
                psi.setString(7, x.exp_createdate);
                psi.setString(8, x.exp_changedate);
                psi.setString(9, x.exp_userid);
                psi.setString(10, x.exp_desc);
                psi.setString(11, x.exp_ref);
                psi.setDouble(12, x.exp_amt);
                psi.setString(13, x.exp_active);

                psi.executeUpdate();
                m = new String[]{BlueSeerUtils.SuccessBit, BlueSeerUtils.addRecordSuccess};
            }
        } else {
            m = new String[]{BlueSeerUtils.ErrorBit, BlueSeerUtils.addRecordAlreadyExists};
        }

    } catch (SQLException s) {
        MainFrame.bslog(s);
        m = new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())};
    }

    return m;
}

    public static String[] updateExpMstr(exp_mstr x) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "updateExpMstr"});
        ObjectMapper objectMapper = new ObjectMapper();
        try {
            String jsonString = objectMapper.writeValueAsString(x);
            return jsonToStringArray(sendServerPost(list, jsonString, null, "dataServFAP"));
        } catch (IOException ex) {
            bslog(ex);
            return new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())};
        }
    }

    String[] m;
    String sql = "UPDATE exp_mstr SET "
               + "exp_site = ?, exp_entity = ?, exp_name = ?, "
               + "exp_acct = ?, exp_cc = ?, exp_createdate = ?, exp_changedate = ?, exp_userid = ?, "
               + "exp_desc = ?, exp_ref = ?, exp_amt = ?, exp_active = ? "
               + "WHERE exp_id = ?";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setString(1, x.exp_site);
        ps.setString(2, x.exp_entity);
        ps.setString(3, x.exp_name);
        ps.setString(4, x.exp_acct);
        ps.setString(5, x.exp_cc);
        ps.setString(6, x.exp_createdate);
        ps.setString(7, x.exp_changedate);
        ps.setString(8, x.exp_userid);
        ps.setString(9, x.exp_desc);
        ps.setString(10, x.exp_ref);
        ps.setDouble(11, x.exp_amt);
        ps.setString(12, x.exp_active);
        ps.setString(13, x.exp_id);

        ps.executeUpdate();
        m = new String[]{BlueSeerUtils.SuccessBit, BlueSeerUtils.updateRecordSuccess};

    } catch (SQLException s) {
        MainFrame.bslog(s);
        m = new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())};
    }

    return m;
}

    public static String[] deleteExpMstr(exp_mstr x) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "deleteExpMstr"});
        ObjectMapper objectMapper = new ObjectMapper();
        try {
            String jsonString = objectMapper.writeValueAsString(x);
            return jsonToStringArray(sendServerPost(list, jsonString, null, "dataServFAP"));
        } catch (IOException ex) {
            bslog(ex);
            return new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())};
        }
    }

    String[] m;
    String sql = "DELETE FROM exp_mstr WHERE exp_id = ?";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setString(1, x.exp_id);
        ps.executeUpdate();
        m = new String[]{BlueSeerUtils.SuccessBit, BlueSeerUtils.deleteRecordSuccess};

    } catch (SQLException s) {
        MainFrame.bslog(s);
        m = new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())};
    }

    return m;
}

    public static exp_mstr getExpMstr(String[] x) {
    exp_mstr r = null;
    String[] m;

    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getExpMstr"});
        list.add(new String[]{"key", x[0]});
        ObjectMapper objectMapper = new ObjectMapper();
        try {
            String returnstring = sendServerPost(list, "", null, "dataServFAP");
            return objectMapper.readValue(returnstring, exp_mstr.class);
        } catch (IOException ex) {
            bslog(ex);
            m = new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())};
            return new exp_mstr(m);
        }
    }

    String sql = "SELECT exp_id, exp_site, exp_entity, exp_name, "
               + "exp_acct, exp_cc, exp_createdate, exp_changedate, exp_userid, "
               + "exp_desc, exp_ref, exp_amt, exp_active "
               + "FROM exp_mstr WHERE exp_id = ?";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setString(1, x[0]);

        try (ResultSet res = ps.executeQuery()) {
            if (res.next()) {
                m = new String[]{BlueSeerUtils.SuccessBit, BlueSeerUtils.getRecordSuccess};
                r = new exp_mstr(
                        m,
                        res.getString("exp_id"),
                        res.getString("exp_site"),
                        res.getString("exp_entity"),
                        res.getString("exp_name"),
                        res.getString("exp_acct"),
                        res.getString("exp_cc"),
                        res.getString("exp_createdate"),
                        res.getString("exp_changedate"),
                        res.getString("exp_userid"),
                        res.getString("exp_desc"),
                        res.getString("exp_ref"),
                        res.getDouble("exp_amt"),
                        res.getString("exp_active")
                );
            } else {
                m = new String[]{BlueSeerUtils.ErrorBit, BlueSeerUtils.noRecordFound};
                r = new exp_mstr(m);
            }
        }
    } catch (SQLException s) {
        MainFrame.bslog(s);
        m = new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())};
        r = new exp_mstr(m);
    }

    return r;
}


    public static ArrayList<String[]> getRecurringExpenseRecords(String site, String showall) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getRecurringExpenseRecords"});
        list.add(new String[]{"param1", site});
        list.add(new String[]{"param2", showall});
        try {
            return jsonToArrayListStringArray(sendServerPost(list, "", null, "dataServFAP"));
        } catch (IOException ex) {
            bslog(ex);
            return null;
        }
    }

    ArrayList<String[]> myarray = new ArrayList<>();

    String activeFilter = "1".equals(showall) ? "" : "AND exp_active = '1' ";
    String sql = "SELECT exp_id, exp_site, exp_entity, exp_name, exp_desc, exp_acct, exp_amt, pos_totamt "
               + "FROM exp_mstr "
               + "LEFT OUTER JOIN pos_mstr ON pos_key = exp_id "
               + "AND pos_entrydate LIKE ? "
               + "WHERE exp_entity <> '' "
               + activeFilter
               + "AND exp_site = ?";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        DateFormat dfdate = new SimpleDateFormat("yyyy-MM-dd");
        String monthPrefix = dfdate.format(new java.util.Date()).substring(0, 8) + "%";

        ps.setString(1, monthPrefix);
        ps.setString(2, site);

        try (ResultSet res = ps.executeQuery()) {
            while (res.next()) {
                myarray.add(new String[]{
                        res.getString("exp_id"),
                        res.getString("exp_site"),
                        res.getString("exp_entity"),
                        res.getString("exp_name"),
                        res.getString("exp_desc"),
                        res.getString("exp_acct"),
                        res.getString("exp_amt"),
                        res.getString("pos_totamt")
                });
            }
        }
    } catch (SQLException e) {
        MainFrame.bslog(e);
    }

    return myarray;
}

    public static ArrayList<String[]> getRecurringExpenseHistory(String key) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getRecurringExpenseHistory"});
        list.add(new String[]{"param1", key});
        try {
            return jsonToArrayListStringArray(sendServerPost(list, "", null, "dataServFAP"));
        } catch (IOException ex) {
            bslog(ex);
            return null;
        }
    }

    ArrayList<String[]> myarray = new ArrayList<>();

    String sql = "SELECT pos_key, pos_nbr, pos_entity, pos_entityname, "
               + "pos_entrydate, pos_aracct, pos_totamt "
               + "FROM pos_mstr "
               + "WHERE pos_key = ? "
               + "ORDER BY pos_entrydate DESC";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setString(1, key);

        try (ResultSet res = ps.executeQuery()) {
            while (res.next()) {
                myarray.add(new String[]{
                        res.getString("pos_key"),
                        res.getString("pos_nbr"),
                        res.getString("pos_entity"),
                        res.getString("pos_entityname"),
                        res.getString("pos_entrydate"),
                        res.getString("pos_aracct"),
                        res.getString("pos_totamt")
                });
            }
        }
    } catch (SQLException e) {
        MainFrame.bslog(e);
    }

    return myarray;
}

    
    public static double getRecurringIncomeTotal(String site) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getRecurringIncomeTotal"});
        list.add(new String[]{"param1", site});
        try {
            return jsonToDouble(sendServerPost(list, "", null, "dataServFAP"));
        } catch (IOException ex) {
            bslog(ex);
            return 0.00;
        }
    }

    double totincome = 0.00;
    String sql = "SELECT exp_amt FROM exp_mstr "
               + "WHERE exp_id = 'bsint' "
               + "AND exp_entity = '' "
               + "AND exp_site = ?";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setString(1, site);

        try (ResultSet res = ps.executeQuery()) {
            while (res.next()) {
                totincome += bsParseDouble(res.getString("exp_amt"));
            }
        }
    } catch (SQLException e) {
        MainFrame.bslog(e);
    }

    return totincome;
}

    public static double getCashTranInvAssetTotal() {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getCashTranInvAssetTotal"});
        try {
            return jsonToDouble(sendServerPost(list, "", null, "dataServFAP"));
        } catch (IOException ex) {
            bslog(ex);
            return 0.00;
        }
    }

    double r = 0.00;
    String sql = "SELECT SUM(in_qoh * it_mtl_cost) AS total "
               + "FROM in_mstr "
               + "INNER JOIN item_mstr ON it_item = in_item "
               + "WHERE it_code = 'A'";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql);
         ResultSet res = ps.executeQuery()) {

        if (res.next()) {
            r = res.getDouble("total");
        }

    } catch (SQLException e) {
        MainFrame.bslog(e);
    }

    return r;
}


    
    
    
    // misc
    public static String getCashTranBrowseView(String[] keys) {
    JSONArray jsonarray = new JSONArray();

    String sql = "SELECT pos_nbr, pos_site, pos_key, pos_type, pos_entity, pos_entityname, "
               + "pos_entrydate, pos_totqty, pos_totamt "
               + "FROM pos_mstr "
               + "WHERE pos_entrydate >= ? "
               + "AND pos_entrydate <= ? "
               + "AND pos_site = ? "
               + "ORDER BY pos_nbr DESC";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setString(1, keys[0]);
        ps.setString(2, keys[1]);
        ps.setString(3, keys[2]);

        try (ResultSet res = ps.executeQuery()) {
            while (res.next()) {
                JSONArray rowArray = new JSONArray();
                rowArray.put("detail");
                rowArray.put(res.getString("pos_nbr"));
                rowArray.put(res.getString("pos_key"));
                rowArray.put(res.getString("pos_type"));
                rowArray.put(res.getString("pos_entity"));
                rowArray.put(res.getString("pos_entityname"));
                rowArray.put(res.getString("pos_entrydate"));
                rowArray.put(bsNumber(res.getDouble("pos_totqty")));
                rowArray.put(bsNumber(res.getDouble("pos_totamt")));
                rowArray.put("click_tbd");
                jsonarray.put(rowArray);
            }
        }
    } catch (SQLException e) {
        MainFrame.bslog(e);
    }

    return jsonarray.toString();
}

    public static String getCashTranBrowseViewDet(String key) {
    JSONArray jsonarray = new JSONArray();

    String sql = "SELECT posd_nbr, posd_item, posd_desc, posd_ref, posd_qty, posd_netprice "
               + "FROM pos_det "
               + "WHERE posd_nbr = ?";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setString(1, key);

        try (ResultSet res = ps.executeQuery()) {
            while (res.next()) {
                JSONArray rowArray = new JSONArray();
                rowArray.put(res.getString("posd_nbr"));
                rowArray.put(res.getString("posd_item"));
                rowArray.put(res.getString("posd_desc"));
                rowArray.put(res.getString("posd_ref"));
                rowArray.put(res.getString("posd_qty"));
                rowArray.put(res.getString("posd_netprice"));
                jsonarray.put(rowArray);
            }
        }
    } catch (SQLException e) {
        MainFrame.bslog(e);
    }

    return jsonarray.toString();
}

    
    public static String[] cashBuy(ArrayList<String[]> details, String[] headers) {
    // headers = vendorid, expensenbr, effdate, ref, po, site, currency
    // details = item, qty, price
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "cashBuy"});
        ObjectMapper objectMapper = new ObjectMapper();
        try {
            String jsonString = objectMapper.writeValueAsString(details)
                    + "=_=" + objectMapper.writeValueAsString(headers);
            return jsonToStringArray(sendServerPost(list, jsonString, null, "dataServFAP"));
        } catch (IOException ex) {
            bslog(ex);
            return new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())};
        }
    }

    vd_mstr vd = getVendMstr(new String[]{headers[0]});
    int receiverNbr = OVData.getNextNbr("receiver");
    int batchid = OVData.getNextNbr("batch");
    String[] terms = OVData.getTermsResults(parseDate(headers[2]), vd.vd_terms());

    ArrayList<fapData.vod_mstr> vodlist = new ArrayList<>();
    ArrayList<rcvData.recv_det> recvlist = new ArrayList<>();
    ArrayList<ordData.pos_det> posdlist = new ArrayList<>();

    double totamt = 0.00;
    double totqty = 0.00;
    int j = 0;

    for (String[] d : details) {
        int lineNbr = j + 1;
        double qty = bsParseDouble(d[1]);
        double price = bsParseDouble(d[2]);

        // create vod list
        fapData.vod_mstr x = new fapData.vod_mstr(
                null,
                headers[1], // id
                String.valueOf(receiverNbr), // rvid
                lineNbr, // rvdline
                d[0], // item
                qty, // qty
                price, // price
                headers[2], // date
                headers[0], // vend
                headers[3], // invoice 
                vd.vd_ap_acct(),
                vd.vd_ap_cc(),
                headers[4], // po
                lineNbr, // poline
                "1" // auto approved
        );
        vodlist.add(x);

        // create receiver det 
        rcvData.recv_det rvd = new rcvData.recv_det(
                null,
                String.valueOf(receiverNbr), // receiver
                headers[4], // po
                lineNbr, // poline
                headers[3], // packingslip
                d[0], // item
                qty, // qty
                headers[2],
                price,
                price,
                0,
                "", // lot
                "", // wh
                "", // serial
                "", // loc
                "", // jobnbr
                headers[5],
                "", // status
                lineNbr, // rline
                0, // voqty
                price, // cost
                "EA" // uom    
        );
        recvlist.add(rvd);

        // create pos_det
        ordData.pos_det posd = new ordData.pos_det(
                null,
                headers[1],
                bsNumber(j),
                d[0],
                "", // desc
                "", // ref
                d[1],
                d[2],
                "0",
                d[2],
                "0",
                "", // acct
                "" // cc
        );
        posdlist.add(posd);

        totamt += qty * price;
        totqty += qty;
        j++;
    } // end of detail loop

    // create AP 
    fapData.ap_mstr ap = new fapData.ap_mstr(
            null,
            "", // ap_id
            headers[0], // ap_vend
            headers[1], // ap_nbr
            totamt, // ap_amt
            totamt, // ap_base_amt
            headers[2], // ap_effdate 
            headers[2], // ap_entdate        
            terms[0],
            "V", // ap_type
            "auto-voucher", // ap_rmks
            String.valueOf(receiverNbr), // ap_ref
            vd.vd_terms(), // ap_terms
            vd.vd_ap_acct(), // ap_acct
            vd.vd_ap_cc(), // ap_cc
            "0", // ap_applied
            "o", // ap_status
            vd.vd_bank(), // ap_bank
            vd.vd_curr(), // ap_curr
            headers[6], // ap_base_curr
            headers[1], // ap_check // in this case voucher number is reference field
            String.valueOf(batchid), // ap_batch
            headers[5], // ap_site
            "Receipt",
            "",
            "1",
            "",
            0,
            0,
            "" // ap_paymethod
    );

    // recv_mstr
    rcvData.recv_mstr rv = new rcvData.recv_mstr(
            null,
            String.valueOf(receiverNbr),
            headers[0],
            headers[2],
            "", // status
            headers[3],
            bsmf.MainFrame.userid,
            vd.vd_ap_acct(),
            vd.vd_ap_cc(),
            vd.vd_terms(),
            headers[5],
            "", // confdate
            "", // ref
            "" // remarks
    );

    // pos_mstr         
    ordData.pos_mstr pos = new ordData.pos_mstr(
            null,
            headers[1],
            String.valueOf(receiverNbr),
            "buy",
            vd.vd_addr(),
            vd.vd_name(),
            headers[2],
            "", // time
            vd.vd_ap_acct(),
            vd.vd_ap_cc(),
            bsNumber(totqty),
            bsNumber(j),
            "0", // tax
            currformatDouble(totamt),
            vd.vd_bank(),
            currformatDouble(totamt),
            "", // status
            headers[5]
    );

    addPOSTransaction(posdlist, pos);
    return addReceiverTransaction(recvlist, rv, ap, vodlist);
}
    
    public static String[] cashSell(ArrayList<String[]> details, String[] headers) {
    // headers = cust, transnbr, po, site, currency, remarks
    // details = "Line", "Item", "Qty", "Price", "Desc", "Ref"
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "cashSell"});
        ObjectMapper objectMapper = new ObjectMapper();
        try {
            String jsonString = objectMapper.writeValueAsString(details)
                    + "=_=" + objectMapper.writeValueAsString(headers);
            return jsonToStringArray(sendServerPost(list, jsonString, null, "dataServFAP"));
        } catch (IOException ex) {
            bslog(ex);
            return new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())};
        }
    }

    String[] message = new String[]{"", ""};

    String arSql = "INSERT INTO ar_mstr "
                 + "(ar_cust, ar_nbr, ar_amt, ar_type, ar_ref, ar_rmks, "
                 + "ar_entdate, ar_effdate, ar_paiddate, ar_acct, ar_cc, "
                 + "ar_status, ar_bank, ar_curr, ar_base_curr, ar_site) "
                 + "VALUES (?, ?, ?, 'P', ?, ?, ?, ?, ?, ?, ?, 'c', ?, ?, ?, ?)";

    String ardSql = "INSERT INTO ard_mstr "
                  + "(ard_nbr, ard_cust, ard_ref, ard_line, ard_date, ard_amt, ard_amt_tax, ard_acct, ard_cc) "
                  + "VALUES (?, ?, ?, ?, ?, ?, '0', ?, ?)";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement arPs = con.prepareStatement(arSql);
         PreparedStatement ardPs = con.prepareStatement(ardSql)) {

        DateFormat dfdate = new SimpleDateFormat("yyyy-MM-dd");
        java.util.Date now = new java.util.Date();
        String formattedDate = dfdate.format(now);

        String acct = OVData.getDefaultARAcct();
        String cc = OVData.getDefaultARCC();

        int shipperid = OVData.getNextNbr("shipper");
        String key = String.valueOf(shipperid);

        boolean iserror = shpData.CreateShipperHdr(
                key,
                headers[3],
                key,
                headers[0], // sh_cust
                headers[0], // sh_ship
                headers[1].replace("'", ""), // sh_so
                headers[2].replace("'", ""), // sh_po
                headers[2].replace("'", ""), // sh_ref
                formattedDate, // duedate
                formattedDate, // orddate
                headers[5].replace("'", ""), // sh_rmks
                "",
                "A" // shipvia, ShipType
        );

        if (iserror) {
            return new String[]{"1", "Error creating shipper header"};
        }

        double totamt = 0.00;
        double totqty = 0.00;

        // details = "Line", "Item", "Qty", "Price", "Desc", "Ref"
        for (String[] d : details) {
            shpData.CreateShipperDet(
                    key, d[1], "", "", "", "", d[2], "EA",
                    d[3], "0", d[3], formattedDate,
                    d[4], d[0], headers[3], "", "", "0"
            );
            double qty = bsParseDouble(d[2]);
            double price = bsParseDouble(d[3]);
            totamt += qty * price;
            totqty += qty;
        }

        // now confirm shipment
        message = confirmShipperTransaction("cash", key, now);
        if ("1".equals(message[0])) {
            return message;
        }

        // now emulate AR payment
        String batchnbr = String.valueOf(OVData.getNextNbr("ar"));

        arPs.setString(1, headers[0]);
        arPs.setString(2, batchnbr);
        arPs.setString(3, currformatDouble(totamt).replace(defaultDecimalSeparator, '.'));
        arPs.setInt(4, shipperid);
        arPs.setString(5, headers[5]);
        arPs.setString(6, formattedDate);
        arPs.setString(7, formattedDate);
        arPs.setString(8, formattedDate);
        arPs.setString(9, acct);
        arPs.setString(10, cc);
        arPs.setString(11, OVData.getDefaultARBank());
        arPs.setString(12, headers[4]);
        arPs.setString(13, headers[4]);
        arPs.setString(14, headers[3]);
        arPs.executeUpdate();

        int j = 0;
        for (String[] d : details) {
            double lineAmt = bsParseDouble(d[2]) * bsParseDouble(d[3]);

            ardPs.setString(1, batchnbr);
            ardPs.setString(2, headers[0]);
            ardPs.setInt(3, shipperid);
            ardPs.setInt(4, j + 1);
            ardPs.setString(5, formattedDate);
            ardPs.setString(6, currformatDouble(lineAmt));
            ardPs.setString(7, acct);
            ardPs.setString(8, cc);
            ardPs.addBatch();
            j++;
        }
        ardPs.executeBatch();

        // update AR entry for original invoices with status and open amt  
        boolean error = OVData.ARUpdate(batchnbr);
        if (!error) {
            error = fglData.glEntryFromARPayment(batchnbr, now);
        }

        // now POS
        ordData.pos_mstr pos = new ordData.pos_mstr(
                null,
                headers[1],
                key,
                "sell",
                headers[0], // cust
                "", // name
                formattedDate, // date
                "", // time
                acct,
                cc,
                bsNumber(totqty),
                bsNumber(j),
                "0", // tax
                currformatDouble(totamt),
                OVData.getDefaultARBank(),
                currformatDouble(totamt),
                "", // status
                headers[5]
        );

        // create pos_det
        ArrayList<ordData.pos_det> posdlist = new ArrayList<>();
        j = 0;
        for (String[] d : details) {
            ordData.pos_det posd = new ordData.pos_det(
                    null,
                    headers[1],
                    bsNumber(j),
                    d[1],
                    "", // desc
                    "", // ref
                    d[2],
                    d[3],
                    "0",
                    d[3],
                    "0",
                    acct, // acct
                    cc // cc
            );
            posdlist.add(posd);
            j++;
        }

        addPOSTransaction(posdlist, pos);

        if (!error) {
            message = new String[]{"0", "sell complete"};
        } else {
            message = new String[]{"1", "Unable to complete sell transaction"};
        }

        if (OVData.isAutoPost()) {
            fglData.PostGL();
        }

    } catch (SQLException s) {
        bsmf.MainFrame.show(getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName()));
        MainFrame.bslog(s);
    }

    return message;
}

    public static String[] cashExpense(ArrayList<String[]> details, String[] headers) {
    // headers = vendorid, expensenbr, effdate, ref, po, site, currency, remarks
    // details = "Line", "Item", "Qty", "Price", "Ref", "Acct"
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "cashExpense"});
        ObjectMapper objectMapper = new ObjectMapper();
        try {
            String jsonString = objectMapper.writeValueAsString(details)
                    + "=_=" + objectMapper.writeValueAsString(headers);
            return jsonToStringArray(sendServerPost(list, jsonString, null, "dataServFAP"));
        } catch (IOException ex) {
            bslog(ex);
            return new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())};
        }
    }

    String[] vi = getVendInfo(headers[0]); // addr, acct, cc, currency, bank, terms, site
    int batchid = OVData.getNextNbr("batch");

    int j = 0;
    double totamt = 0.00;
    double totqty = 0.00;

    ArrayList<fapData.vod_mstr> list = new ArrayList<>();
    for (String[] d : details) {
        int line = bsParseInt(d[0]);
        double qty = bsParseDouble(d[2].replace(defaultDecimalSeparator, '.'));
        double price = bsParseDouble(d[3].replace(defaultDecimalSeparator, '.'));

        fapData.vod_mstr y = new fapData.vod_mstr(
                null,
                headers[1],
                "expense",
                line,
                d[1],
                qty,
                price,
                headers[2],
                headers[0],
                headers[1],
                d[5],
                vi[2],
                headers[4],
                line,
                "1"
        );
        list.add(y);

        j++;
        totamt += qty * price;
        totqty += qty;
    }

    fapData.ap_mstr x = new fapData.ap_mstr(
            null,
            "", // ap_id
            headers[0], // ap_vend
            headers[1], // ap_nbr
            totamt, // ap_amt
            totamt, // ap_base_amt
            headers[2], // ap_effdate
            headers[2], // ap_entdate
            headers[2], // ap_duedate        
            "V", // ap_type
            headers[7], // ap_rmks
            headers[4], // ap_ref
            vi[5], // ap_terms
            vi[1], // ap_acct
            vi[2], // ap_cc
            "0", // ap_applied
            "o", // ap_status
            vi[4], // ap_bank
            vi[3], // ap_curr
            vi[3], // ap_base_curr
            headers[1], // ap_check // in this case voucher number is reference field
            bsNumber(batchid), // ap_batch
            headers[5], // ap_site
            "Expense",
            "",
            "1",
            "",
            0,
            0,
            "" // ap_paymethod
    );

    // now POS
    ordData.pos_mstr pos = new ordData.pos_mstr(
            null,
            headers[1],
            headers[1],
            "expense",
            headers[0], // entity
            "", // name
            headers[2], // date
            "", // time
            vi[1],
            vi[2],
            bsNumber(totqty),
            bsNumber(j),
            "0", // tax
            currformatDouble(totamt),
            vi[4],
            currformatDouble(totamt),
            "", // status
            headers[5]
    );

    // create pos_det
    ArrayList<ordData.pos_det> posdlist = new ArrayList<>();
    j = 0;
    for (String[] d : details) {
        ordData.pos_det posd = new ordData.pos_det(
                null,
                headers[1],
                bsNumber(j),
                d[1],
                "", // desc
                "", // ref
                d[2],
                d[3],
                "0",
                d[3],
                "0",
                vi[1], // acct
                vi[2] // cc
        );
        posdlist.add(posd);
        j++;
    }

    addPOSTransaction(posdlist, pos);

    return VouchAndPayTransaction("AP-Cash", list, x, false);
}

    public static String[] cashIncome(ArrayList<String[]> details, String[] headers) {
    // headers = cust, transnbr, effdate, desc, site, currency, ref
    // details = "Line", "Item", "Qty", "Price", "Ref", "Acct"
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "cashSell"}); // Note: verify if server expects "cashIncome"
        ObjectMapper objectMapper = new ObjectMapper();
        try {
            String jsonString = objectMapper.writeValueAsString(details)
                    + "=_=" + objectMapper.writeValueAsString(headers);
            return jsonToStringArray(sendServerPost(list, jsonString, null, "dataServFAP"));
        } catch (IOException ex) {
            bslog(ex);
            return new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())};
        }
    }

    String[] message = new String[]{"", ""};

    String glSql = "INSERT INTO gl_tran "
                 + "(glt_line, glt_acct, glt_cc, glt_effdate, glt_amt, glt_base_amt, "
                 + "glt_curr, glt_base_curr, glt_ref, glt_site, glt_type, glt_desc, glt_userid, glt_entdate) "
                 + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'JL', ?, ?, ?)";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement glPs = con.prepareStatement(glSql)) {

        DateFormat dfdate = new SimpleDateFormat("yyyy-MM-dd");
        String entDate = dfdate.format(new java.util.Date());

        String bank = OVData.getDefaultARBank();
        String cashacct = OVData.getDefaultBankAcct(bank);
        String cc = OVData.getDefaultCC();

        double totamt = 0.00;
        ArrayList<ordData.pos_det> posdlist = new ArrayList<>();
        int j = 0;

        for (String[] d : details) {
            double price = bsParseDouble(d[3]);
            String creditAmt = currformatDouble(price * -1).replace(defaultDecimalSeparator, '.');
            String debitAmt = currformatDouble(price).replace(defaultDecimalSeparator, '.');
            String desc = d[1].replace(",", "");

            // Credit Income Account
            glPs.setString(1, d[0]);
            glPs.setString(2, d[5]);
            glPs.setString(3, cc);
            glPs.setString(4, headers[2]);
            glPs.setString(5, creditAmt);
            glPs.setString(6, creditAmt);
            glPs.setString(7, headers[5]);
            glPs.setString(8, headers[5]);
            glPs.setString(9, headers[1]);
            glPs.setString(10, headers[4]);
            glPs.setString(11, desc);
            glPs.setString(12, bsmf.MainFrame.userid);
            glPs.setString(13, entDate);
            glPs.addBatch();

            // Debit Cash Account
            glPs.setString(1, "1");
            glPs.setString(2, cashacct);
            glPs.setString(3, cc);
            glPs.setString(4, headers[2]);
            glPs.setString(5, debitAmt);
            glPs.setString(6, debitAmt);
            glPs.setString(7, headers[5]);
            glPs.setString(8, headers[5]);
            glPs.setString(9, headers[1]);
            glPs.setString(10, headers[4]);
            glPs.setString(11, desc);
            glPs.setString(12, bsmf.MainFrame.userid);
            glPs.setString(13, entDate);
            glPs.addBatch();

            // Build POS detail record in the same pass
            ordData.pos_det posd = new ordData.pos_det(
                    null,
                    headers[1],
                    bsNumber(j),
                    d[1],
                    "", // desc
                    "", // ref
                    d[2],
                    d[3],
                    "0",
                    d[3],
                    "0",
                    d[5], // acct
                    cc // cc
            );
            posdlist.add(posd);

            totamt += price;
            j++;
        }

        if (j > 0) {
            glPs.executeBatch();

            ordData.pos_mstr pos = new ordData.pos_mstr(
                    null,
                    headers[1],
                    "",
                    "income",
                    headers[0], // cust
                    "", // name
                    entDate, // date
                    "", // time
                    cashacct,
                    cc,
                    bsNumber(j),
                    bsNumber(j),
                    "0", // tax
                    currformatDouble(totamt),
                    bank,
                    currformatDouble(totamt),
                    "", // status
                    headers[4] // site
            );
            addPOSTransaction(posdlist, pos);
            message = new String[]{"0", "income complete"};
        } else {
            message = new String[]{"1", "An Error Occurred in Income"};
        }

        if (OVData.isAutoPost()) {
            fglData.PostGL();
        }

    } catch (SQLException s) {
        bsmf.MainFrame.show(getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName()));
        MainFrame.bslog(s);
    }

    return message;
}

    public static String[] cashExpenseRecurring(ArrayList<String[]> details, String[] headers) {
    // headers = site
    // details = "History", "ID", "Site", "Entity", "Name", "Desc", "Acct", "Amt", "ThisMonth?", "ExactAmt", "Pay?", "dummyyesno"
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "cashExpenseRecurring"});
        ObjectMapper objectMapper = new ObjectMapper();
        try {
            String jsonString = objectMapper.writeValueAsString(details)
                    + "=_=" + objectMapper.writeValueAsString(headers);
            return jsonToStringArray(sendServerPost(list, jsonString, null, "dataServFAP"));
        } catch (IOException ex) {
            bslog(ex);
            return new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())};
        }
    }

    String[] message = new String[]{"", ""};

    String apSql = "INSERT INTO ap_mstr "
                 + "(ap_vend, ap_site, ap_nbr, ap_amt, ap_type, ap_ref, ap_rmks, "
                 + "ap_entdate, ap_effdate, ap_duedate, ap_curr, ap_acct, ap_cc, "
                 + "ap_terms, ap_status, ap_bank) "
                 + "VALUES (?, ?, ?, ?, 'V', ?, '', ?, ?, ?, ?, ?, ?, ?, 'o', ?)";

    String vodSql = "INSERT INTO vod_mstr "
                  + "(vod_id, vod_vend, vod_rvdid, vod_rvdline, vod_item, vod_qty, "
                  + "vod_voprice, vod_date, vod_invoice, vod_expense_acct, vod_expense_cc) "
                  + "VALUES (?, ?, 'expense', '1', ?, '1', ?, ?, ?, ?, ?)";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement apPs = con.prepareStatement(apSql);
         PreparedStatement vodPs = con.prepareStatement(vodSql)) {

        DateFormat dfdate = new SimpleDateFormat("yyyy-MM-dd");
        java.util.Date now = new java.util.Date();
        String formattedDate = dfdate.format(now);
        String[] vi = getVendInfo(headers[0]); // addr, acct, cc, currency, bank, terms, site

        for (String[] d : details) {
            if (!Boolean.parseBoolean(d[10])) { // if not selected in checkbox
                continue;
            }

            int exp = OVData.getNextNbr("expensenumber");
            String key = String.valueOf(exp);
            String exactAmtStr = d[9].replace(defaultDecimalSeparator, '.');
            double totamt = bsParseDouble(exactAmtStr);

            // Insert ap_mstr
            apPs.setString(1, d[3]);
            apPs.setString(2, d[2]);
            apPs.setString(3, key);
            apPs.setString(4, exactAmtStr);
            apPs.setString(5, d[3]); // PreparedStatement handles single quotes safely
            apPs.setString(6, formattedDate);
            apPs.setString(7, formattedDate);
            apPs.setString(8, formattedDate);
            apPs.setString(9, vi[3]);
            apPs.setString(10, vi[1]);
            apPs.setString(11, vi[2]);
            apPs.setString(12, vi[5]);
            apPs.setString(13, vi[4]);
            apPs.executeUpdate();

            // Insert vod_mstr
            vodPs.setString(1, key);
            vodPs.setString(2, d[3]);
            vodPs.setString(3, d[5]);
            vodPs.setString(4, exactAmtStr);
            vodPs.setString(5, formattedDate);
            vodPs.setString(6, d[1]);
            vodPs.setString(7, d[6]);
            vodPs.setString(8, vi[2]);
            vodPs.executeUpdate();

            message = fapData.APExpense(
                    OVData.getNextNbr("batch"),
                    OVData.getDefaultCurrency(),
                    now,
                    exp,
                    key,
                    d[1],
                    d[3],
                    totamt,
                    "AP-Cash"
            );

            if (!BlueSeerUtils.ErrorBit.equals(message[0])) {
                message = new String[]{"0", "expense complete"};
            }

            // now POS: one POS record per recurring expense line in details
            ArrayList<ordData.pos_det> posdlist = new ArrayList<>();
            ordData.pos_det posd = new ordData.pos_det(
                    null,
                    key,
                    "1",
                    d[5],
                    d[5], // desc
                    "", // ref
                    d[2],
                    d[3],
                    "0",
                    d[3],
                    "0",
                    vi[1], // acct
                    vi[2] // cc
            );
            posdlist.add(posd);

            ordData.pos_mstr pos = new ordData.pos_mstr(
                    null,
                    key,
                    d[1],
                    "expense",
                    d[3], // entity
                    d[4], // name
                    formattedDate, // date
                    "", // time
                    vi[1],
                    vi[2],
                    "1", // totqty
                    "1", // totlines
                    "0", // tax
                    currformatDouble(totamt),
                    vi[4],
                    currformatDouble(totamt),
                    "", // status
                    d[2]
            );
            addPOSTransaction(posdlist, pos);
        }

        if (OVData.isAutoPost()) {
            fglData.PostGL();
        }

    } catch (SQLException s) {
        bsmf.MainFrame.show(getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName()));
        MainFrame.bslog(s);
    }

    return message;
}

    public static String updateRecurExp_Income(String site, String amt) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "updateRecurExp_Income"});
        list.add(new String[]{"param1", site});
        list.add(new String[]{"param2", amt});
        try {
            return sendServerPost(list, "", null, "dataServFAP");
        } catch (IOException ex) {
            bslog(ex);
            return "";
        }
    }

    String r = "";
    String selectSql = "SELECT 1 FROM exp_mstr WHERE exp_id = 'bsint' AND exp_site = ?";
    String insertSql = "INSERT INTO exp_mstr (exp_id, exp_site, exp_amt) VALUES ('bsint', ?, ?)";
    String updateSql = "UPDATE exp_mstr SET exp_amt = ? WHERE exp_id = 'bsint' AND exp_site = ?";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectPs = con.prepareStatement(selectSql)) {

        selectPs.setString(1, site);

        boolean exists;
        try (ResultSet res = selectPs.executeQuery()) {
            exists = res.next();
        }

        if (!exists) {
            try (PreparedStatement insertPs = con.prepareStatement(insertSql)) {
                insertPs.setString(1, site);
                insertPs.setString(2, amt);
                insertPs.executeUpdate();
                r = "income set";
            }
        } else {
            try (PreparedStatement updatePs = con.prepareStatement(updateSql)) {
                updatePs.setString(1, amt);
                updatePs.setString(2, site);
                updatePs.executeUpdate();
                r = "income updated";
            }
        }

    } catch (SQLException e) {
        MainFrame.bslog(e);
    }

    return r;
}

    public static String updateExpActive(String key, String status) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "updateExpActive"});
        list.add(new String[]{"param1", key});
        list.add(new String[]{"param2", status});
        try {
            return sendServerPost(list, "", null, "dataServFAP");
        } catch (IOException ex) {
            bslog(ex);
            return "";
        }
    }

    String r = "";
    String sql = "UPDATE exp_mstr SET exp_active = ? WHERE exp_id = ?";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setBoolean(1, BlueSeerUtils.ConvertStringToBool(status));
        ps.setString(2, key);
        ps.executeUpdate();

    } catch (SQLException e) {
        MainFrame.bslog(e);
    }

    return r;
}

    
    public static String getVoucherBrowseView(String[] keys) {
    JSONArray jsonarray = new JSONArray();

    boolean isRefBlank = keys[0].isBlank();
    String sql = isRefBlank
            ? "SELECT ap_nbr, ap_status, ap_ref, ap_rmks, ap_vend, ap_amt, ap_subtype, ap_approved "
              + "FROM ap_mstr "
              + "WHERE ap_vend >= ? "
              + "AND ap_vend <= ? "
              + "AND ap_nbr >= ? "
              + "AND ap_nbr <= ? "
              + "AND ap_type = 'V' "
              + "ORDER BY ap_nbr DESC"
            : "SELECT ap_nbr, ap_status, ap_ref, ap_rmks, ap_vend, ap_amt, ap_subtype, ap_approved "
              + "FROM ap_mstr "
              + "WHERE ap_ref LIKE ? "
              + "AND ap_type = 'V' "
              + "ORDER BY ap_nbr DESC";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        if (isRefBlank) {
            String fromVend = keys[1].isBlank() ? bsmf.MainFrame.lowchar : keys[1];
            String toVend = keys[2].isBlank() ? bsmf.MainFrame.hichar : keys[2];
            String fromNbr = keys[3].isBlank() ? bsmf.MainFrame.lowchar : keys[3];
            String toNbr = keys[4].isBlank() ? bsmf.MainFrame.hichar : keys[4];

            ps.setString(1, fromVend);
            ps.setString(2, toVend);
            ps.setString(3, fromNbr);
            ps.setString(4, toNbr);
        } else {
            ps.setString(1, "%" + keys[0] + "%");
        }

        try (ResultSet res = ps.executeQuery()) {
            while (res.next()) {
                JSONArray rowArray = new JSONArray();
                rowArray.put("select");
                rowArray.put(res.getString("ap_nbr"));
                rowArray.put(res.getString("ap_vend"));
                rowArray.put(res.getString("ap_subtype"));
                rowArray.put(res.getString("ap_ref"));
                rowArray.put(res.getString("ap_rmks"));
                rowArray.put(res.getString("ap_status"));
                rowArray.put(bsNumber(res.getDouble("ap_amt")));
                rowArray.put(ConvertIntToYesNo(res.getInt("ap_approved")));
                jsonarray.put(rowArray);
            }
        }
    } catch (SQLException e) {
        MainFrame.bslog(e);
    }

    return jsonarray.toString();
}

    public static String getVoucherBrowseDetView(String po, String line) {
    JSONArray jsonarray = new JSONArray();

    String sql = "SELECT rvd_id, rvd_poline, rvd_item, rvd_packingslip, "
               + "rvd_date, rvd_netprice, rvd_qty, rvd_voqty "
               + "FROM recv_det "
               + "WHERE rvd_po = ? "
               + "AND rvd_poline = ?";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setString(1, po);
        ps.setString(2, line);

        try (ResultSet res = ps.executeQuery()) {
            while (res.next()) {
                JSONArray rowArray = new JSONArray();
                rowArray.put("select");
                rowArray.put(res.getString("rvd_id"));
                rowArray.put(res.getString("rvd_poline"));
                rowArray.put(res.getString("rvd_item"));
                rowArray.put(res.getString("rvd_packingslip"));
                rowArray.put(res.getString("rvd_date"));
                rowArray.put(bsNumber(res.getDouble("rvd_netprice")));
                rowArray.put(bsNumber(res.getDouble("rvd_qty")));
                rowArray.put(bsNumber(res.getDouble("rvd_voqty")));
                jsonarray.put(rowArray);
            }
        }
    } catch (SQLException e) {
        MainFrame.bslog(e);
    }

    return jsonarray.toString();
}

    public static String getFapRptPickerData(String[] keys) {
    JSONArray jsonarray = new JSONArray();

    if ("poByOrdDateRange".equals(keys[0])) {
        String sql = "SELECT po_nbr, po_vend, vd_name, po_site, po_rmks, po_ord_date, po_due_date, po_status, "
                   + "SUM(pod_ord_qty * pod_netprice) AS total "
                   + "FROM po_mstr "
                   + "INNER JOIN pod_mstr ON pod_nbr = po_nbr "
                   + "INNER JOIN vd_mstr ON vd_addr = po_vend "
                   + "WHERE po_ord_date >= ? "
                   + "AND po_ord_date <= ? "
                   + "GROUP BY po_nbr, po_vend, vd_name, po_site, po_rmks, po_ord_date, po_due_date, po_status "
                   + "ORDER BY po_nbr DESC";

        try (Connection con = (ds != null)
                ? ds.getConnection()
                : DriverManager.getConnection(url + db, user, pass);
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, keys[1]);
            ps.setString(2, keys[2]);

            try (ResultSet res = ps.executeQuery()) {
                while (res.next()) {
                    JSONArray rowArray = new JSONArray();
                    rowArray.put("select");
                    rowArray.put(res.getString("po_nbr"));
                    rowArray.put(res.getString("po_vend"));
                    rowArray.put(res.getString("vd_name"));
                    rowArray.put(res.getString("po_rmks"));
                    rowArray.put(res.getString("po_ord_date"));
                    rowArray.put(res.getString("po_due_date"));
                    rowArray.put(res.getString("po_status"));
                    rowArray.put(currformat(res.getString("total")));
                    jsonarray.put(rowArray);
                }
            }
        } catch (SQLException e) {
            MainFrame.bslog(e);
        }
    }

    return jsonarray.toString();
}

    public static ArrayList<String[]> getAPExpenseByVendor(String fromdate, String todate, String fromvend, String tovend, String site) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getAPExpenseByVendor"});
        list.add(new String[]{"param1", fromdate});
        list.add(new String[]{"param2", todate});
        list.add(new String[]{"param3", fromvend});
        list.add(new String[]{"param4", tovend});
        list.add(new String[]{"param5", site});
        try {
            return jsonToArrayListStringArray(sendServerPost(list, "", null, "dataServFAP"));
        } catch (IOException ex) {
            bslog(ex);
            return null;
        }
    }

    ArrayList<String[]> myarray = new ArrayList<>();

    String sql = "SELECT ap_vend, SUM(vod_voprice * vod_qty) AS total "
               + "FROM ap_mstr "
               + "INNER JOIN vod_mstr ON vod_id = ap_nbr "
               + "WHERE ap_vend >= ? "
               + "AND ap_vend <= ? "
               + "AND ap_effdate >= ? "
               + "AND ap_effdate <= ? "
               + "AND ap_type <> 'V' "
               + "AND ap_status = 'c' "
               + "GROUP BY ap_vend";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setString(1, fromvend);
        ps.setString(2, tovend);
        ps.setString(3, fromdate);
        ps.setString(4, todate);

        try (ResultSet res = ps.executeQuery()) {
            while (res.next()) {
                myarray.add(new String[]{
                        res.getString("ap_vend"),
                        res.getString("total")
                });
            }
        }
    } catch (SQLException e) {
        MainFrame.bslog(e);
    }

    return myarray;
}

    public static ArrayList<String[]> getAPExpenseByAcct(String fromdate, String todate, String fromvend, String tovend, String site) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getAPExpenseByAcct"});
        list.add(new String[]{"param1", fromdate});
        list.add(new String[]{"param2", todate});
        list.add(new String[]{"param3", fromvend});
        list.add(new String[]{"param4", tovend});
        list.add(new String[]{"param5", site});
        try {
            return jsonToArrayListStringArray(sendServerPost(list, "", null, "dataServFAP"));
        } catch (IOException ex) {
            bslog(ex);
            return null;
        }
    }

    ArrayList<String[]> myarray = new ArrayList<>();

    String sql = "SELECT vod_expense_acct, SUM(vod_voprice * vod_qty) AS total "
               + "FROM ap_mstr "
               + "INNER JOIN vod_mstr ON vod_id = ap_nbr "
               + "WHERE ap_vend >= ? "
               + "AND ap_vend <= ? "
               + "AND ap_effdate >= ? "
               + "AND ap_effdate <= ? "
               + "AND ap_type <> 'V' "
               + "AND ap_status = 'c' "
               + "GROUP BY vod_expense_acct";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setString(1, fromvend);
        ps.setString(2, tovend);
        ps.setString(3, fromdate);
        ps.setString(4, todate);

        try (ResultSet res = ps.executeQuery()) {
            while (res.next()) {
                myarray.add(new String[]{
                        res.getString("vod_expense_acct"),
                        res.getString("total")
                });
            }
        }
    } catch (SQLException e) {
        MainFrame.bslog(e);
    }

    return myarray;
}

    public static ArrayList<String[]> getCashTranChartExpense(String fromdate, String todate, String site) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getCashTranChartExpense"});
        list.add(new String[]{"param1", fromdate});
        list.add(new String[]{"param2", todate});
        list.add(new String[]{"param3", site});
        try {
            return jsonToArrayListStringArray(sendServerPost(list, "", null, "dataServFAP"));
        } catch (IOException ex) {
            bslog(ex);
            return null;
        }
    }

    ArrayList<String[]> myarray = new ArrayList<>();

    String sql = "SELECT posd_acct, ac_desc, SUM(posd_netprice * posd_qty) AS total "
               + "FROM pos_det "
               + "INNER JOIN pos_mstr ON pos_nbr = posd_nbr "
               + "INNER JOIN ac_mstr ON ac_id = posd_acct "
               + "WHERE pos_entrydate >= ? "
               + "AND pos_entrydate <= ? "
               + "AND pos_type = 'expense' "
               + "AND pos_site = ? "
               + "GROUP BY posd_acct, ac_desc "
               + "ORDER BY posd_acct DESC";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setString(1, fromdate);
        ps.setString(2, todate);
        ps.setString(3, site);

        try (ResultSet res = ps.executeQuery()) {
            while (res.next()) {
                myarray.add(new String[]{
                        res.getString("ac_desc"),
                        res.getString("total")
                });
            }
        }
    } catch (SQLException e) {
        MainFrame.bslog(e);
    }

    return myarray;
}

    public static ArrayList<String[]> getCashTranChartBuySell(String fromdate, String todate, String site) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getCashTranChartBuySell"});
        list.add(new String[]{"param1", fromdate});
        list.add(new String[]{"param2", todate});
        list.add(new String[]{"param3", site});
        try {
            return jsonToArrayListStringArray(sendServerPost(list, "", null, "dataServFAP"));
        } catch (IOException ex) {
            bslog(ex);
            return null;
        }
    }

    ArrayList<String[]> myarray = new ArrayList<>();

    String sql = "SELECT posd_acct, ac_desc, SUM(posd_netprice * posd_qty) AS total "
               + "FROM pos_det "
               + "INNER JOIN pos_mstr ON pos_nbr = posd_nbr "
               + "INNER JOIN ac_mstr ON ac_id = posd_acct "
               + "WHERE pos_entrydate >= ? "
               + "AND pos_entrydate <= ? "
               + "AND pos_type <> 'expense' "
               + "AND pos_site = ? "
               + "GROUP BY posd_acct, ac_desc "
               + "ORDER BY posd_acct DESC";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setString(1, fromdate);
        ps.setString(2, todate);
        ps.setString(3, site);

        try (ResultSet res = ps.executeQuery()) {
            while (res.next()) {
                myarray.add(new String[]{
                        res.getString("ac_desc"),
                        res.getString("total")
                });
            }
        }
    } catch (SQLException e) {
        MainFrame.bslog(e);
    }

    return myarray;
}

    
    public static String[] getPOsummaryChargesTaxes(String po) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getPOsummaryChargesTaxes"});
        list.add(new String[]{"param1", po});
        try {
            return jsonToStringArray(sendServerPost(list, "", null, "dataServFAP"));
        } catch (IOException ex) {
            bslog(ex);
            return new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())};
        }
    }

    String[] r = new String[]{"0", "0", "0"}; // gross, tax, sac
    double taxamt = 0.00;
    double sacamt = 0.00;
    double grossamt = 0.00;

    String podSql = "SELECT pod_listprice, pod_ord_qty FROM pod_mstr WHERE pod_nbr = ?";
    String pomSql = "SELECT pom_type, pom_amttype, pom_amt FROM po_meta WHERE pom_nbr = ?";
    String potSql = "SELECT pot_type, pot_amttype, pot_amt FROM po_tax WHERE pot_nbr = ?";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement podPs = con.prepareStatement(podSql);
         PreparedStatement pomPs = con.prepareStatement(pomSql);
         PreparedStatement potPs = con.prepareStatement(potSql)) {

        podPs.setString(1, po);
        try (ResultSet res = podPs.executeQuery()) {
            while (res.next()) {
                grossamt += (bsParseDouble(res.getString("pod_listprice")) * bsParseDouble(res.getString("pod_ord_qty")));
            }
        }

        pomPs.setString(1, po);
        try (ResultSet res = pomPs.executeQuery()) {
            while (res.next()) {
                String pomType = res.getString("pom_type");
                String pomAmtType = res.getString("pom_amttype");
                double pomAmt = bsParseDouble(res.getString("pom_amt"));

                if ("tax".equals(pomType)) {
                    if ("amount".equals(pomAmtType)) {
                        taxamt += pomAmt;
                    } else {
                        taxamt += (grossamt + (grossamt * (pomAmt / 100)));
                    }
                } else if ("charge".equals(pomType) || "discount".equals(pomType)) {
                    if ("amount".equals(pomAmtType)) {
                        sacamt += pomAmt;
                    } else {
                        sacamt += (grossamt + (grossamt * (pomAmt / 100)));
                    }
                }
            }
        }

        // standard taxes from header po_tax
        potPs.setString(1, po);
        try (ResultSet res = potPs.executeQuery()) {
            while (res.next()) {
                if ("tax".equals(res.getString("pot_type"))) {
                    double potAmt = bsParseDouble(res.getString("pot_amt"));
                    if ("amount".equals(res.getString("pot_amttype"))) {
                        taxamt += potAmt;
                    } else {
                        taxamt += (grossamt + (grossamt * (potAmt / 100)));
                    }
                }
            }
        }

        r[0] = bsNumber(grossamt);
        r[1] = bsNumber(taxamt);
        r[2] = bsNumber(sacamt);

    } catch (SQLException e) {
        MainFrame.bslog(e);
    }

    return r;
}

    public static void updateAPVoucherStatus(String nbr, String status) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "updateAPVoucherStatus"});
        list.add(new String[]{"param1", nbr});
        list.add(new String[]{"param2", status});
        try {
            sendServerPost(list, "", null, "dataServFAP");
        } catch (IOException ex) {
            bslog(ex);
        }
        return;
    }

    String sql = "UPDATE ap_mstr SET ap_status = ? WHERE ap_type = 'V' AND ap_nbr = ?";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setString(1, status);
        ps.setString(2, nbr);
        ps.executeUpdate();

    } catch (SQLException e) {
        MainFrame.bslog(e);
    }
}

    public static void approveAPVoucher(String nbr, String status) {
    String sql = "UPDATE ap_mstr SET ap_approved = ? WHERE ap_type = 'V' AND ap_nbr = ?";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setString(1, status);
        ps.setString(2, nbr);
        ps.executeUpdate();

    } catch (SQLException e) {
        MainFrame.bslog(e);
    }
}

    public static String getVendPaymentsByYear(String[] keys) {
    JSONArray jsonarray = new JSONArray();

    String sql = "sqlite".equals(bsmf.MainFrame.dbtype)
            ? "SELECT vd_addr, vd_name, vd_line1, vd_city, vd_state, vd_zip, vd_curr, "
              + "SUM(ap_amt) AS total, strftime('%Y', ap_effdate) "
              + "FROM ap_mstr INNER JOIN vd_mstr ON vd_addr = ap_vend "
              + "WHERE strftime('%Y', ap_effdate) = ? "
              + "AND ap_vend >= ? "
              + "AND ap_vend <= ? "
              + "AND ap_type = 'c' "
              + "AND ap_status <> 'void' "
              + "AND vd_1099 = '1' "
              + "AND vd_site = ? "
              + "GROUP BY vd_addr, strftime('%Y', ap_effdate)"
            : "SELECT vd_addr, vd_name, vd_line1, vd_city, vd_state, vd_zip, vd_curr, "
              + "SUM(ap_amt) AS total, YEAR(ap_effdate) "
              + "FROM ap_mstr INNER JOIN vd_mstr ON vd_addr = ap_vend "
              + "WHERE YEAR(ap_effdate) = ? "
              + "AND ap_vend >= ? "
              + "AND ap_vend <= ? "
              + "AND ap_type = 'c' "
              + "AND ap_status <> 'void' "
              + "AND vd_1099 = '1' "
              + "AND vd_site = ? "
              + "GROUP BY vd_addr, vd_name, vd_line1, vd_city, vd_state, vd_zip, vd_curr, YEAR(ap_effdate)";

    try (Connection con = (ds != null)
            ? ds.getConnection()
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setString(1, keys[0]);
        ps.setString(2, keys[1]);
        ps.setString(3, keys[2]);
        ps.setString(4, keys[3]);

        try (ResultSet res = ps.executeQuery()) {
            while (res.next()) {
                JSONArray rowArray = new JSONArray();
                rowArray.put("select");
                rowArray.put(res.getString("vd_addr"));
                rowArray.put(res.getString("vd_name"));
                rowArray.put(res.getString("vd_line1"));
                rowArray.put(res.getString("vd_city"));
                rowArray.put(res.getString("vd_state"));
                rowArray.put(res.getString("vd_zip"));
                rowArray.put(res.getString("vd_curr"));
                rowArray.put(currformatDouble(res.getDouble("total")));
                jsonarray.put(rowArray);
            }
        }
    } catch (SQLException e) {
        MainFrame.bslog(e);
    }

    return jsonarray.toString();
}

    
    public static String getVoucherStatus(String nbr) {
    String status = "";
    String sql = "SELECT ap_status FROM ap_mstr WHERE ap_type = 'V' AND ap_nbr = ?";

    try (Connection con = (ds != null)? ds.getConnection(): DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        ps.setString(1, nbr);

        try (ResultSet res = ps.executeQuery()) {
            if (res.next()) {
                status = res.getString("ap_status");
            }
        }
    } catch (SQLException e) {
        MainFrame.bslog(e);
    }

    return status;
}

    
    public static boolean APCheckRun_apd_mstr(JTable mytable, int batchid) {
    boolean r = false;
    String sql = "INSERT INTO apd_mstr (apd_batch, apd_vend, apd_nbr, apd_ref, apd_voamt) VALUES (?, ?, ?, ?, ?)";

    try (Connection con = (ds != null) 
            ? ds.getConnection() 
            : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sql)) {

        for (int i = 0; i < mytable.getRowCount(); i++) {
            String voamt = bsFormatDouble(bsParseDouble(mytable.getValueAt(i, 6).toString()))
                    .replace(defaultDecimalSeparator, '.');

            ps.setInt(1, batchid);
            ps.setString(2, mytable.getValueAt(i, 0).toString());
            ps.setString(3, mytable.getValueAt(i, 2).toString());
            ps.setString(4, mytable.getValueAt(i, 3).toString());
            ps.setString(5, voamt);
            ps.addBatch();
        }

        ps.executeBatch();
        r = true;

    } catch (SQLException e) {
        MainFrame.bslog(e);
    }

    return r;
}

    public static boolean APCheckRunUpdateVouchers(int batchid, Connection bscon) throws SQLException {
    String selectSql = "SELECT ap_nbr, ap_amt, apd_voamt, ap_applied "
                     + "FROM apd_mstr "
                     + "INNER JOIN ap_mstr ON ap_nbr = apd_nbr "
                     + "WHERE apd_batch = ?";

    String updateSql = "UPDATE ap_mstr "
                     + "SET ap_applied = ?, ap_status = ? "
                     + "WHERE ap_type = 'V' AND ap_nbr = ?";

    try (PreparedStatement selectPs = bscon.prepareStatement(selectSql);
         PreparedStatement updatePs = bscon.prepareStatement(updateSql)) {

        selectPs.setInt(1, batchid);

        try (ResultSet res = selectPs.executeQuery()) {
            while (res.next()) {
                String voucher = res.getString("ap_nbr");
                double apamt = res.getDouble("ap_amt");
                double checkamt = res.getDouble("apd_voamt");
                double applied = res.getDouble("ap_applied");
                double newamt = applied + checkamt;

                String status = (apamt <= newamt) ? "c" : "o";

                updatePs.setString(1, currformatDoubleUS(newamt));
                updatePs.setString(2, status);
                updatePs.setString(3, voucher);
                updatePs.addBatch();
            }
        }

        updatePs.executeBatch();
        return true;
    }
}

    private static boolean _APCheckRunUpdateVouchers(int batchid, Connection bscon) throws SQLException {
    String selectSql = "SELECT ap_nbr, ap_amt, apd_voamt, ap_applied "
                     + "FROM apd_mstr "
                     + "INNER JOIN ap_mstr ON ap_nbr = apd_nbr "
                     + "WHERE apd_batch = ?";

    String updateSql = "UPDATE ap_mstr "
                     + "SET ap_applied = ?, ap_status = ? "
                     + "WHERE ap_type = 'V' AND ap_nbr = ?";

    try (PreparedStatement selectPs = bscon.prepareStatement(selectSql);
         PreparedStatement updatePs = bscon.prepareStatement(updateSql)) {

        selectPs.setInt(1, batchid);

        try (ResultSet res = selectPs.executeQuery()) {
            while (res.next()) {
                String voucher = res.getString("ap_nbr");
                double apamt = res.getDouble("ap_amt");
                double checkamt = res.getDouble("apd_voamt");
                double applied = res.getDouble("ap_applied");
                double newamt = applied + checkamt;

                String status = (apamt <= newamt) ? "c" : "o";

                updatePs.setString(1, currformatDoubleUS(newamt));
                updatePs.setString(2, status);
                updatePs.setString(3, voucher);
                updatePs.addBatch();
            }
        }

        updatePs.executeBatch();
        return true;
    }
}

    
    public static String[] addUpdateAPCtrl(ap_ctrl x) {
        if (bsmf.MainFrame.remoteDB && ! bsmf.MainFrame.isSSHConnected) {
            ArrayList<String[]> list = new ArrayList<String[]>();
            list.add(new String[]{"id","addUpdateAPCtrl"});
            ObjectMapper objectMapper = new ObjectMapper();
            try {
                String jsonString = objectMapper.writeValueAsString(x);
                return jsonToStringArray(sendServerPost(list, jsonString, null, "dataServFIN"));
            } catch (IOException ex) {
                bslog(ex);
                return new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())};
            }
        }
        int rows = 0;
        String[] m = new String[2];
        String sqlSelect = "SELECT * FROM  ap_ctrl"; // there should always be only 1 or 0 records 
        String sqlInsert = "insert into ap_ctrl (apc_bank, apc_assetacct, apc_autovoucher, apc_apacct, apc_varchar ) "
                        + " values (?,?,?,?,?); "; 
        String sqlUpdate = "update ap_ctrl set apc_bank = ?, apc_assetacct = ?, apc_autovoucher = ?,  apc_apacct = ?, apc_varchar = ?; ";
        try (Connection con = (ds == null ? DriverManager.getConnection(url + db, user, pass) : ds.getConnection());
             PreparedStatement ps = con.prepareStatement(sqlSelect);) {
          try (ResultSet res = ps.executeQuery();
               PreparedStatement psi = con.prepareStatement(sqlInsert);
               PreparedStatement psu = con.prepareStatement(sqlUpdate);) {  
            if (! res.isBeforeFirst()) {
            psi.setString(1, x.apc_bank);
            psi.setString(2, x.apc_assetacct);
            psi.setString(3, x.apc_autovoucher);
            psi.setString(4, x.apc_apacct);
            psi.setString(5, x.apc_varchar);
             rows = psi.executeUpdate();
            m = new String[] {BlueSeerUtils.SuccessBit, BlueSeerUtils.addRecordSuccess};
            } else {
            psu.setString(1, x.apc_bank);
            psu.setString(2, x.apc_assetacct);
            psu.setString(3, x.apc_autovoucher);
            psu.setString(4, x.apc_apacct);
            psu.setString(5, x.apc_varchar);
            rows = psu.executeUpdate();
            m = new String[] {BlueSeerUtils.SuccessBit, BlueSeerUtils.updateRecordSuccess};    
            }
          } catch (SQLException s) {
	       MainFrame.bslog(s);
               m = new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())}; 
          }
        } catch (SQLException s) {
	       MainFrame.bslog(s);
               m = new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())}; 
        }
        return m;
    }
   
    public static ap_ctrl getAPCtrl(String[] x) {
        ap_ctrl r = null;
        String[] m = new String[2];
        if (bsmf.MainFrame.remoteDB && ! bsmf.MainFrame.isSSHConnected) {
            ArrayList<String[]> list = new ArrayList<String[]>();
            list.add(new String[]{"id","getAPCtrl"});
            list.add(new String[]{"param1",x[0]});
            ObjectMapper objectMapper = new ObjectMapper();
            try {
                String returnstring = sendServerPost(list, "", null, "dataServFIN");
                r = objectMapper.readValue(returnstring, ap_ctrl.class); 
                return r;
            } catch (IOException ex) {
                bslog(ex);
                m = new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())}; 
                r = new ap_ctrl(m);
                return r;
            }
        }
        String sql = "select * from ap_ctrl;";
        try (Connection con = (ds == null ? DriverManager.getConnection(url + db, user, pass) : ds.getConnection());
	PreparedStatement ps = con.prepareStatement(sql);) {
             try (ResultSet res = ps.executeQuery();) {
                if (! res.isBeforeFirst()) {
                m = new String[]{BlueSeerUtils.ErrorBit, BlueSeerUtils.noRecordFound};
                r = new ap_ctrl(m);
                } else {
                    while(res.next()) {
                        m = new String[]{BlueSeerUtils.SuccessBit, BlueSeerUtils.getRecordSuccess};
                        r = new ap_ctrl(m, 
                                res.getString("apc_bank"),
                                res.getString("apc_assetacct"),
                                res.getString("apc_autovoucher"),
                                res.getString("apc_apacct"),
                                res.getString("apc_varchar")
                        );
                    }
                }
            }
        } catch (SQLException s) {   
	       MainFrame.bslog(s);  
               m = new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())}; 
               r = new ap_ctrl(m);
        }
        return r;
    }
    
    
    public record ap_mstr(String[] m, String ap_id, String ap_vend, String ap_nbr, 
        double ap_amt, double ap_base_amt, String ap_effdate, String ap_entdate, String ap_duedate,
        String ap_type, String ap_rmks, String ap_ref, String ap_terms, String ap_acct,
        String ap_cc, String ap_applied, String ap_status, String ap_bank, String ap_curr,
        String ap_base_curr, String ap_check, String ap_batch, String ap_site, String ap_subtype,
        String ap_entrytype, String ap_approved, String ap_approver, double ap_amt_tax, double ap_amt_sac, String ap_paymethod) {
        public ap_mstr(String[]m) {
            this(m, "", "", "", 0, 0, "", "", "", "", "", 
                    "", "", "", "", "", "", "", "", "", "",
                    "", "", "", "", "", "", 0, 0, "");
        }
    }
    
    public record apd_mstr(String[] m, String apd_batch, String apd_vend, String apd_nbr, 
        String apd_ref, String apd_check, double apd_voamt) {
        public apd_mstr(String[]m) {
            this(m, "", "", "", "", "", 0);
        }
    }
    
    public record vod_mstr(String[] m, String vod_id, String vod_rvdid, int vod_rvdline, 
        String vod_item, double vod_qty, double vod_voprice, String vod_date, String vod_vend,
        String vod_invoice, String vod_expense_acct, String vod_expense_cc, String vod_po, int vod_poline,
        String vod_approved) {
        public vod_mstr(String[]m) {
            this(m, "", "", 0, "", 0, 0, "", "", "", "",
                    "", "", 0, "" );
        }
    }
    
    public record VoucherAP(String[] m, ap_mstr ap, ArrayList<vod_mstr> vod) {
        public VoucherAP(String[] m) {
            this (m, null, null);
        }
    }
    
    public record ap_ctrl (String[] m, String apc_bank, String apc_assetacct, 
        String apc_autovoucher, String apc_apacct, String apc_varchar) {
        public ap_ctrl(String[] m) {
            this(m,"", "", "", "", "");
        }
    } 
    
    public record exp_mstr(String[] m, String exp_id, String exp_site, String exp_entity, String exp_name,
        String exp_acct, String exp_cc, String exp_createdate, String exp_changedate, String exp_userid,
        String exp_desc, String exp_ref, double exp_amt, String exp_active) {
        public exp_mstr(String[]m) {
            this(m, "", "", "", "", "", "", "", "", "", "",
                    "", 0, "" );
        }
    }

    
}
