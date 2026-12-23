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
package com.blueseer.utl;

import bsmf.MainFrame;
import static bsmf.MainFrame.bslog;
import static bsmf.MainFrame.db;
import static bsmf.MainFrame.dbtype;
import static bsmf.MainFrame.driver;
import static bsmf.MainFrame.ds;
import static bsmf.MainFrame.pass;
import static bsmf.MainFrame.url;
import static bsmf.MainFrame.user;
import com.blueseer.adm.admData.ftp_mstr;
import static com.blueseer.adm.admData.getSiteName;
import com.blueseer.edi.EDI;
import static com.blueseer.edi.EDI.escapeDelimiter;
import static com.blueseer.utl.BlueSeerUtils.cleanDirString;
import static com.blueseer.utl.BlueSeerUtils.getMessageTag;
import static com.blueseer.utl.BlueSeerUtils.jsonToArrayListString;
import static com.blueseer.utl.BlueSeerUtils.jsonToArrayListStringArray;
import static com.blueseer.utl.BlueSeerUtils.jsonToBoolean;
import static com.blueseer.utl.BlueSeerUtils.jsonToStringArray;
import static com.blueseer.utl.BlueSeerUtils.sendServerPost;
import static com.blueseer.utl.OVData.getSMTPCredentials;
import static com.blueseer.utl.OVData.getSysMetaValue;
import static com.blueseer.utl.OVData.sendEmail;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.net.MalformedURLException;
import java.net.UnknownHostException;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSetMetaData;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import jcifs.smb.NtlmPasswordAuthentication;
import jcifs.smb.SmbException;
import jcifs.smb.SmbFile;
import jcifs.smb.SmbFileInputStream;

/**
 *
 * @author terryva
 */
public class EDData {
    
    
       
    public static boolean addEDIAttributeRecord(String sndid, String rcvid, String doc, String key, String value) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "addEDIAttributeRecord"});
        list.add(new String[]{"param1", sndid});
        list.add(new String[]{"param2", rcvid});
        list.add(new String[]{"param3", doc});
        list.add(new String[]{"param4", key});
        list.add(new String[]{"param5", value});
        try {
            return jsonToBoolean(sendServerPost(list, "", null, "dataServEDI"));
        } catch (IOException ex) {
            bslog(ex);
            return false;
        }
    }

    boolean r = false;
    String selectSql = "SELECT 1 FROM edi_attr WHERE exa_sndid = ? AND exa_rcvid = ? AND exa_doc = ? AND exa_key = ?";
    String insertSql = "INSERT INTO edi_attr (exa_sndid, exa_rcvid, exa_doc, exa_key, exa_value) VALUES (?, ?, ?, ?, ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, sndid);
        selectStmt.setString(2, rcvid);
        selectStmt.setString(3, doc);
        selectStmt.setString(4, key);

        try (ResultSet res = selectStmt.executeQuery()) {
            if (!res.next()) {
                try (PreparedStatement insertStmt = con.prepareStatement(insertSql)) {
                    insertStmt.setString(1, sndid);
                    insertStmt.setString(2, rcvid);
                    insertStmt.setString(3, doc);
                    insertStmt.setString(4, key);
                    insertStmt.setString(5, value);
                    insertStmt.executeUpdate();
                    r = true;
                }
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return r;
}

    public static boolean deleteEDIAttributeRecord(String sndid, String rcvid, String doc, String key) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "deleteEDIAttributeRecord"});
        list.add(new String[]{"param1", sndid});
        list.add(new String[]{"param2", rcvid});
        list.add(new String[]{"param3", doc});
        list.add(new String[]{"param4", key});
        try {
            return jsonToBoolean(sendServerPost(list, "", null, "dataServEDI"));
        } catch (IOException ex) {
            bslog(ex);
            return false;
        }
    }

    boolean r = false;
    String deleteSql = "DELETE FROM edi_attr WHERE exa_sndid = ? AND exa_rcvid = ? AND exa_doc = ? AND exa_key = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement deleteStmt = con.prepareStatement(deleteSql)) {

        deleteStmt.setString(1, sndid);
        deleteStmt.setString(2, rcvid);
        deleteStmt.setString(3, doc);
        deleteStmt.setString(4, key);
        deleteStmt.executeUpdate();
        r = true;

    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return r;
}

    public static boolean addAS2AttributeRecord(String as2id, String metatype, String key, String value) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "addAS2AttributeRecord"});
        list.add(new String[]{"param1", as2id});
        list.add(new String[]{"param2", metatype});
        list.add(new String[]{"param3", key});
        list.add(new String[]{"param4", value});
        try {
            return jsonToBoolean(sendServerPost(list, "", null, "dataServEDI"));
        } catch (IOException ex) {
            bslog(ex);
            return false;
        }
    }

    boolean r = false;
    String selectSql = "SELECT 1 FROM as2_meta WHERE as2m_id = ? AND as2m_type = ? AND as2m_key = ?";
    String insertSql = "INSERT INTO as2_meta (as2m_id, as2m_type, as2m_key, as2m_value) VALUES (?, ?, ?, ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, as2id);
        selectStmt.setString(2, metatype);
        selectStmt.setString(3, key);

        try (ResultSet res = selectStmt.executeQuery()) {
            if (!res.next()) {
                try (PreparedStatement insertStmt = con.prepareStatement(insertSql)) {
                    insertStmt.setString(1, as2id);
                    insertStmt.setString(2, metatype);
                    insertStmt.setString(3, key);
                    insertStmt.setString(4, value);
                    insertStmt.executeUpdate();
                    r = true;
                }
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return r;
}

    
    public static boolean addEDIPartner(ArrayList<String> list, String delim) {
    boolean r = false;

    String selectEdpSql = "SELECT 1 FROM edp_partner WHERE edp_id = ?";
    String insertEdpSql = "INSERT INTO edp_partner (edp_id, edp_desc, edp_site) VALUES (?, ?, ?)";
    String selectEdpdSql = "SELECT 1 FROM edpd_partner WHERE edpd_parent = ? AND edpd_alias = ?";
    String insertEdpdSql = "INSERT INTO edpd_partner (edpd_parent, edpd_alias, edpd_default) VALUES (?, ?, ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectEdpStmt = con.prepareStatement(selectEdpSql);
         PreparedStatement insertEdpStmt = con.prepareStatement(insertEdpSql);
         PreparedStatement selectEdpdStmt = con.prepareStatement(selectEdpdSql);
         PreparedStatement insertEdpdStmt = con.prepareStatement(insertEdpdSql)) {

        for (String rec : list) {
            String[] ld = rec.split(delim, -1);

            /* edp_partner */
            selectEdpStmt.setString(1, ld[0]);
            try (ResultSet res = selectEdpStmt.executeQuery()) {
                if (!res.next()) {
                    insertEdpStmt.setString(1, ld[0]);
                    insertEdpStmt.setString(2, ld[1]);
                    insertEdpStmt.setString(3, ld[4]);
                    insertEdpStmt.executeUpdate();
                }
            }

            /* edpd_partner */
            selectEdpdStmt.setString(1, ld[0]);
            selectEdpdStmt.setString(2, ld[2]);
            try (ResultSet res = selectEdpdStmt.executeQuery()) {
                if (!res.next()) {
                    insertEdpdStmt.setString(1, ld[0]);
                    insertEdpdStmt.setString(2, ld[2]);
                    insertEdpdStmt.setString(3, ld[3]);
                    insertEdpdStmt.executeUpdate();
                    r = true;
                }
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return r;
}

    public static boolean addEDIXref(ArrayList<String> list, String delim) {
    boolean r = false;

    String selectSql = "SELECT 1 FROM edi_xref WHERE exr_bsgs = ? AND exr_tpgs = ? AND exr_tpaddr = ? AND exr_bsaddr = ? AND exr_type = ? AND exr_site = ?";
    String insertSql = "INSERT INTO edi_xref (exr_bsgs, exr_tpgs, exr_tpaddr, exr_bsaddr, exr_type, exr_site) VALUES (?, ?, ?, ?, ?, ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         PreparedStatement insertStmt = con.prepareStatement(insertSql)) {

        for (String rec : list) {
            String[] ld = rec.split(delim, -1);

            selectStmt.setString(1, ld[0]);
            selectStmt.setString(2, ld[1]);
            selectStmt.setString(3, ld[2]);
            selectStmt.setString(4, ld[3]);
            selectStmt.setString(5, ld[4]);
            selectStmt.setString(6, ld[5]);

            try (ResultSet res = selectStmt.executeQuery()) {
                if (!res.next()) {
                    insertStmt.setString(1, ld[0]);
                    insertStmt.setString(2, ld[1]);
                    insertStmt.setString(3, ld[2]);
                    insertStmt.setString(4, ld[3]);
                    insertStmt.setString(5, ld[4]);
                    insertStmt.setString(6, ld[5]);
                    insertStmt.executeUpdate();
                    r = true;
                }
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return r;
}

    
    public static boolean addEDIDocumentStructures(ArrayList<String> list) {
    boolean r = false;

    String selectEddSql = "SELECT 1 FROM edi_doc WHERE edd_id = ?";
    String insertEddSql = "INSERT INTO edi_doc (edd_id, edd_desc, edd_type, edd_subtype, edd_segdelim, edd_priority, edd_landmark, edd_enabled) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
    String selectEdidSql = "SELECT 1 FROM edi_docdet WHERE edid_id = ? AND edid_role = ? AND edid_rectype = ? AND edid_valuetype = ? AND edid_tag = ? AND edid_value = ?";
    String insertEdidSql = "INSERT INTO edi_docdet (edid_id, edid_role, edid_rectype, edid_valuetype, edid_row, edid_col, edid_length, edid_regex, edid_value, edid_tag, edid_enabled) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectEddStmt = con.prepareStatement(selectEddSql);
         PreparedStatement insertEddStmt = con.prepareStatement(insertEddSql);
         PreparedStatement selectEdidStmt = con.prepareStatement(selectEdidSql);
         PreparedStatement insertEdidStmt = con.prepareStatement(insertEdidSql)) {

        for (String rec : list) {
            String[] ld = rec.split(":", -1);

            /* edi_doc */
            selectEddStmt.setString(1, ld[0]);
            try (ResultSet res = selectEddStmt.executeQuery()) {
                if (!res.next()) {
                    insertEddStmt.setString(1, ld[0]);
                    insertEddStmt.setString(2, ld[1]);
                    insertEddStmt.setString(3, ld[2]);
                    insertEddStmt.setString(4, ld[3]);
                    insertEddStmt.setString(5, ld[4]);
                    insertEddStmt.setString(6, ld[5]);
                    insertEddStmt.setString(7, ld[6]);
                    insertEddStmt.setString(8, ld[7]);
                    insertEddStmt.executeUpdate();
                }
            }

            /* edi_docdet */
            selectEdidStmt.setString(1, ld[0]);
            selectEdidStmt.setString(2, ld[8]);
            selectEdidStmt.setString(3, ld[9]);
            selectEdidStmt.setString(4, ld[10]);
            selectEdidStmt.setString(5, ld[16]);
            selectEdidStmt.setString(6, ld[15]);
            try (ResultSet res = selectEdidStmt.executeQuery()) {
                if (!res.next()) {
                    insertEdidStmt.setString(1, ld[0]);
                    insertEdidStmt.setString(2, ld[8]);
                    insertEdidStmt.setString(3, ld[9]);
                    insertEdidStmt.setString(4, ld[10]);
                    insertEdidStmt.setInt(5, ld[11].isEmpty() ? 0 : Integer.parseInt(ld[11].trim()));
                    insertEdidStmt.setInt(6, ld[12].isEmpty() ? 0 : Integer.parseInt(ld[12].trim()));
                    insertEdidStmt.setInt(7, ld[13].isEmpty() ? 0 : Integer.parseInt(ld[13].trim()));
                    insertEdidStmt.setString(8, ld[14]);
                    insertEdidStmt.setString(9, ld[15]);
                    insertEdidStmt.setString(10, ld[16]);
                    insertEdidStmt.setInt(11, ld[17].isEmpty() ? 0 : Integer.parseInt(ld[17].trim()));
                    insertEdidStmt.executeUpdate();
                    r = true;
                }
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return r;
}
   
    public static boolean addEDIMstrRecord(ArrayList<String> list, String delim) {
    boolean r = false;

    String selectSql = "SELECT 1 FROM edi_mstr WHERE edi_id = ? AND edi_doc = ? AND edi_sndgs = ? AND edi_rcvgs = ?";
    String insertSql = "INSERT INTO edi_mstr (" +
            "edi_id, edi_doc, edi_filetype, edi_sndisa, edi_dir, edi_map, edi_sndq, edi_sndgs, edi_rcvisa, edi_rcvq, edi_rcvgs, " +
            "edi_eledelim, edi_segdelim, edi_subdelim, edi_fileprefix, edi_filesuffix, edi_filepath, edi_version, edi_supcode, " +
            "edi_doctypeout, edi_filetypeout, edi_ifs, edi_ofs, edi_fa_required, edi_envelopeall, edi_una, edi_ung, edi_site" +
            ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         PreparedStatement insertStmt = con.prepareStatement(insertSql)) {

        for (String rec : list) {
            String[] ld = rec.split(delim, -1);

            selectStmt.setString(1, ld[0]);
            selectStmt.setString(2, ld[1]);
            selectStmt.setString(3, ld[7]);
            selectStmt.setString(4, ld[10]);

            try (ResultSet res = selectStmt.executeQuery()) {
                if (!res.next()) {
                    for (int idx = 0; idx < 28; idx++) {
                        insertStmt.setString(idx + 1, ld[idx]);
                    }
                    insertStmt.executeUpdate();
                    r = true;
                }
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return r;
}
  
       
    public static String[] getDelimiters(String entity, String doctype) {
    String[] delimiters = new String[3]; // sd, ed, ud
    String selectSql = "SELECT edi_segdelim, edi_eledelim, edi_subdelim FROM edi_mstr WHERE edi_id = ? AND edi_doc = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, entity);
        selectStmt.setString(2, doctype);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                delimiters[0] = Character.toString((char) res.getInt("edi_segdelim"));
                delimiters[1] = Character.toString((char) res.getInt("edi_eledelim"));
                delimiters[2] = Character.toString((char) res.getInt("edi_subdelim"));
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return delimiters;
}

    public static HashMap<String, ArrayList<String[]>> getEDIFFSelectionRules() {
    HashMap<String, ArrayList<String[]>> hm = new HashMap<>();
    ArrayList<String> keys = new ArrayList<>();

    String docSql = "SELECT edd_id FROM edi_doc WHERE edd_enabled = 1";
    String detSql = "SELECT edid_row, edid_col, edid_length, edid_value, edid_rectype, " +
                    "edid_tag, edid_xpath, edid_valuetype, edd_segdelim, edd_eledelim, edid_regex " +
                    "FROM edi_docdet " +
                    "INNER JOIN edi_doc ON edd_id = edid_id " +
                    "WHERE edid_enabled = 1 AND edid_role = 'selection' AND edid_id = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement docStmt = con.prepareStatement(docSql);
         PreparedStatement detStmt = con.prepareStatement(detSql)) {

        try (ResultSet res = docStmt.executeQuery()) {
            while (res.next()) {
                keys.add(res.getString("edd_id"));
            }
        }

        for (String z : keys) {
            detStmt.setString(1, z);
            ArrayList<String[]> x = new ArrayList<>();

            try (ResultSet res = detStmt.executeQuery()) {
                while (res.next()) {
                    String[] s = new String[]{
                        res.getString("edid_row"),
                        res.getString("edid_col"),
                        res.getString("edid_length"),
                        res.getString("edid_value"),
                        res.getString("edid_rectype"),
                        res.getString("edid_tag"),
                        res.getString("edid_xpath"),
                        res.getString("edid_tag"),
                        res.getString("edid_valuetype"),
                        res.getString("edd_segdelim"),
                        res.getString("edd_eledelim"),
                        res.getString("edid_regex")
                    };
                    x.add(s);
                }
            }
            hm.put(z, x);
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return hm;
}

    public static ArrayList<String[]> getEDIFFDataRules(String id) {
    ArrayList<String[]> x = new ArrayList<>();
    String selectSql = "SELECT edid_tag, edid_rectype, edid_valuetype, edid_row, edid_col, edid_length, " +
                       "edid_regex, edid_value, edid_xpath, edd_segdelim, edd_eledelim " +
                       "FROM edi_docdet " +
                       "INNER JOIN edi_doc ON edd_id = edid_id " +
                       "WHERE edid_enabled = 1 AND edid_role = 'data' AND edid_id = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, id);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                String[] s = new String[]{
                    res.getString("edid_tag"),
                    res.getString("edid_rectype"),
                    res.getString("edid_valuetype"),
                    res.getString("edid_row"),
                    res.getString("edid_col"),
                    res.getString("edid_length"),
                    res.getString("edid_regex"),
                    res.getString("edid_value"),
                    res.getString("edid_xpath"),
                    res.getString("edd_segdelim"),
                    res.getString("edd_eledelim")
                };
                x.add(s);
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return x;
}

    
    public static String getEDIFFLandmark(String id) {
    String x = "";
    String selectSql = "SELECT edd_landmark FROM edi_doc WHERE edd_id = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, id);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                x = res.getString("edd_landmark");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return x;
}

    public static String getEDIFFDocType(String id) {
    String x = "";
    String selectSql = "SELECT edd_type FROM edi_doc WHERE edd_id = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, id);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                x = res.getString("edd_type");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return x;
}

    public static String getEDIFFSubType(String id) {
    String x = "";
    String selectSql = "SELECT edd_subtype FROM edi_doc WHERE edd_id = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, id);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                x = res.getString("edd_subtype");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return x;
}

    public static String[] getEDIFileTypeDocType(String id) {
    String[] x = new String[2];
    String selectSql = "SELECT edd_type, edd_subtype FROM edi_doc WHERE edd_id = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, id);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                x[0] = res.getString("edd_subtype"); // filetype
                x[1] = res.getString("edd_type");    // doctype
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return x;
}

    
        /** Returns 21 element Array with Customer (billto) specific EDI setup information
         * 
         * @param billto
         * @param doctype
         * @param dir
         * @return Array with 0=ISA, 1=ISAQUAL, 2=GS, 3=BS_ISA, 4=BS_ISA_QUAL, 5=BS_GS, 6=ELEMDELIM, 7=SEGDELIM, 8=SUBDELIM, 9=FILEPATH, 10=FILEPREFIX, 11=FILESUFFIX,
         * @return 12=X12VERSION, 13=SUPPCODE, 14=edi_doctypeout, 15=edi_filetypeout, 16=edi_ifs, 17=edi_ofs, 
         * @return 18=ediid, 19=edidoc, 20=envelopeall
         */
    public static String[] getEDITPDefaults(String doctype, String gssndid, String gsrcvid) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getEDITPDefaults"});
        list.add(new String[]{"param1", doctype});
        list.add(new String[]{"param2", gssndid});
        list.add(new String[]{"param3", gsrcvid});
        try {
            return jsonToStringArray(sendServerPost(list, "", null, "dataServEDI"));
        } catch (IOException ex) {
            bslog(ex);
            return new String[]{BlueSeerUtils.ErrorBit, getMessageTag(1016, Thread.currentThread().getStackTrace()[1].getMethodName())};
        }
    }

    String[] mystring = new String[]{"", "", "", "", "", "", "0", "0", "0", "", "", "", "", "", "", "", "", "", "", "", "0", "", "", "", ""};
    String selectSql = "SELECT edi_sndisa, edi_sndq, edi_sndgs, edi_rcvisa, edi_rcvq, edi_rcvgs, " +
                       "edi_eledelim, edi_segdelim, edi_subdelim, edi_filepath, edi_fileprefix, edi_filesuffix, " +
                       "edi_version, edi_supcode, edi_doctypeout, edi_filetypeout, edi_ifs, edi_ofs, " +
                       "edi_id, edi_doc, edi_envelopeall, edi_filetype, edi_una, edi_ung, edi_map " +
                       "FROM edi_mstr WHERE edi_doc = ? AND edi_sndgs = ? AND edi_rcvgs = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, doctype);
        selectStmt.setString(2, gssndid);
        selectStmt.setString(3, gsrcvid);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                mystring[0] = res.getString("edi_sndisa");
                mystring[1] = res.getString("edi_sndq");
                mystring[2] = res.getString("edi_sndgs");
                mystring[3] = res.getString("edi_rcvisa");
                mystring[4] = res.getString("edi_rcvq");
                mystring[5] = res.getString("edi_rcvgs");
                mystring[6] = res.getString("edi_eledelim");
                mystring[7] = res.getString("edi_segdelim");
                mystring[8] = res.getString("edi_subdelim");
                mystring[9] = res.getString("edi_filepath");
                mystring[10] = res.getString("edi_fileprefix");
                mystring[11] = res.getString("edi_filesuffix");
                mystring[12] = res.getString("edi_version");
                mystring[13] = res.getString("edi_supcode");
                mystring[14] = res.getString("edi_doctypeout");
                mystring[15] = res.getString("edi_filetypeout");
                mystring[16] = res.getString("edi_ifs");
                mystring[17] = res.getString("edi_ofs");
                mystring[18] = res.getString("edi_id");
                mystring[19] = res.getString("edi_doc");
                mystring[20] = res.getString("edi_envelopeall");
                mystring[21] = res.getString("edi_filetype");
                mystring[22] = res.getString("edi_una");
                mystring[23] = res.getString("edi_ung");
                mystring[24] = res.getString("edi_map");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}
   
    public static String[] getEDITPDefaultsMapTester(String gssndid, String gsrcvid, String outdoctype) {
    String[] mystring = new String[]{"", "", "", "", "", "", "0", "0", "0", "", "", "", "", "", "", "", "", "", "", "", "0", "", "", "", ""};
    String selectSql = "SELECT edi_sndisa, edi_sndq, edi_sndgs, edi_rcvisa, edi_rcvq, edi_rcvgs, " +
                       "edi_eledelim, edi_segdelim, edi_subdelim, edi_filepath, edi_fileprefix, edi_filesuffix, " +
                       "edi_version, edi_supcode, edi_doctypeout, edi_filetypeout, edi_ifs, edi_ofs, " +
                       "edi_id, edi_doc, edi_envelopeall, edi_filetype, edi_una, edi_ung, edi_map " +
                       "FROM edi_mstr WHERE edi_sndgs = ? AND edi_rcvgs = ? AND edi_doctypeout = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, gssndid);
        selectStmt.setString(2, gsrcvid);
        selectStmt.setString(3, outdoctype);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                mystring[0] = res.getString("edi_sndisa");
                mystring[1] = res.getString("edi_sndq");
                mystring[2] = res.getString("edi_sndgs");
                mystring[3] = res.getString("edi_rcvisa");
                mystring[4] = res.getString("edi_rcvq");
                mystring[5] = res.getString("edi_rcvgs");
                mystring[6] = res.getString("edi_eledelim");
                mystring[7] = res.getString("edi_segdelim");
                mystring[8] = res.getString("edi_subdelim");
                mystring[9] = res.getString("edi_filepath");
                mystring[10] = res.getString("edi_fileprefix");
                mystring[11] = res.getString("edi_filesuffix");
                mystring[12] = res.getString("edi_version");
                mystring[13] = res.getString("edi_supcode");
                mystring[14] = res.getString("edi_doctypeout");
                mystring[15] = res.getString("edi_filetypeout");
                mystring[16] = res.getString("edi_ifs");
                mystring[17] = res.getString("edi_ofs");
                mystring[18] = res.getString("edi_id");
                mystring[19] = res.getString("edi_doc");
                mystring[20] = res.getString("edi_envelopeall");
                mystring[21] = res.getString("edi_filetype");
                mystring[22] = res.getString("edi_una");
                mystring[23] = res.getString("edi_ung");
                mystring[24] = res.getString("edi_map");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}

    public static String[] getEDITPDefaultsX(String doctype, String gssndid, String gsrcvid, String map) {
    String[] mystring = new String[]{"", "", "", "", "", "", "0", "0", "0", "", "", "", "", "", "", "", "", "", "", "", "0", "", "", "", "", ""};
    String selectSql = "SELECT edi_sndisa, edi_sndq, edi_sndgs, edi_rcvisa, edi_rcvq, edi_rcvgs, " +
                       "edi_eledelim, edi_segdelim, edi_subdelim, edi_filepath, edi_fileprefix, edi_filesuffix, " +
                       "edi_version, edi_supcode, edi_doctypeout, edi_filetypeout, edi_ifs, edi_ofs, " +
                       "edi_id, edi_doc, edi_envelopeall, edi_filetype, edi_una, edi_ung, edi_map, edi_site " +
                       "FROM edi_mstr WHERE edi_doc = ? AND edi_sndgs = ? AND edi_rcvgs = ? AND edi_map = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, doctype);
        selectStmt.setString(2, gssndid);
        selectStmt.setString(3, gsrcvid);
        selectStmt.setString(4, map);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                mystring[0] = res.getString("edi_sndisa");
                mystring[1] = res.getString("edi_sndq");
                mystring[2] = res.getString("edi_sndgs");
                mystring[3] = res.getString("edi_rcvisa");
                mystring[4] = res.getString("edi_rcvq");
                mystring[5] = res.getString("edi_rcvgs");
                mystring[6] = res.getString("edi_eledelim");
                mystring[7] = res.getString("edi_segdelim");
                mystring[8] = res.getString("edi_subdelim");
                mystring[9] = res.getString("edi_filepath");
                mystring[10] = res.getString("edi_fileprefix");
                mystring[11] = res.getString("edi_filesuffix");
                mystring[12] = res.getString("edi_version");
                mystring[13] = res.getString("edi_supcode");
                mystring[14] = res.getString("edi_doctypeout");
                mystring[15] = res.getString("edi_filetypeout");
                mystring[16] = res.getString("edi_ifs");
                mystring[17] = res.getString("edi_ofs");
                mystring[18] = res.getString("edi_id");
                mystring[19] = res.getString("edi_doc");
                mystring[20] = res.getString("edi_envelopeall");
                mystring[21] = res.getString("edi_filetype");
                mystring[22] = res.getString("edi_una");
                mystring[23] = res.getString("edi_ung");
                mystring[24] = res.getString("edi_map");
                mystring[25] = res.getString("edi_site");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}

    
    public static ArrayList<String> getEDISenderReceiverByDocType(String doctype) {
    ArrayList<String> list = new ArrayList<>();
    String selectSql = "SELECT edi_sndgs, edi_rcvgs FROM edi_mstr WHERE edi_doc = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, doctype);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                String arr = res.getString("edi_sndgs") + "/" + res.getString("edi_rcvgs");
                list.add(arr);
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return list;
}

    public static ArrayList<String> getEDISenderReceiverByDocTypeOUT(String doctype) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getEDISenderReceiverByDocTypeOUT"});
        list.add(new String[]{"param1", doctype});
        try {
            return jsonToArrayListString(sendServerPost(list, "", null, "dataServEDI"));
        } catch (IOException ex) {
            bslog(ex);
            return null;
        }
    }

    ArrayList<String> list = new ArrayList<>();
    String selectSql = "SELECT edi_sndgs, edi_rcvgs FROM edi_mstr WHERE edi_doctypeout = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, doctype);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                String arr = res.getString("edi_sndgs") + "/" + res.getString("edi_rcvgs");
                list.add(arr);
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return list;
}

    
    public static ArrayList<String> getEDIAttributesList(String doctype, String sndid, String rcvid) {
    ArrayList<String> x = new ArrayList<>();

    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getEDIAttributesList"});
        list.add(new String[]{"param1", doctype});
        list.add(new String[]{"param2", sndid});
        list.add(new String[]{"param3", rcvid});
        try {
            return jsonToArrayListString(sendServerPost(list, "", null, "dataServEDI"));
        } catch (IOException ex) {
            bslog(ex);
            return x;
        }
    }

    String selectSql = "SELECT exa_key, exa_value FROM edi_attr WHERE exa_sndid = ? AND exa_rcvid = ? AND exa_doc = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, sndid);
        selectStmt.setString(2, rcvid);
        selectStmt.setString(3, doctype);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                x.add(res.getString("exa_key") + ":" + res.getString("exa_value"));
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return x;
}

    public static ArrayList<String> getAS2AttributesList(String as2id, String metatype) {
    ArrayList<String> x = new ArrayList<>();

    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getAS2AttributesList"});
        list.add(new String[]{"param1", as2id});
        list.add(new String[]{"param2", metatype});
        try {
            return jsonToArrayListString(sendServerPost(list, "", null, "dataServEDI"));
        } catch (IOException ex) {
            bslog(ex);
            return x;
        }
    }

    String selectSql = "SELECT as2m_key, as2m_value FROM as2_meta WHERE as2m_id = ? AND as2m_type = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, as2id);
        selectStmt.setString(2, metatype);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                x.add(res.getString("as2m_key") + ":" + res.getString("as2m_value"));
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return x;
}

    
    public static int getEDIControlNbr(String doctype, String sndid, String rcvid, String key) {
    int nbr = 0;
    String selectSql = "SELECT exa_value AS num FROM edi_attr " +
                       "WHERE exa_sndid = ? AND exa_rcvid = ? AND exa_doc = ? AND exa_key = ?" +
                       (dbtype.equals("sqlite") ? "" : " FOR UPDATE");
    String updateSql = "UPDATE edi_attr SET exa_value = ? " +
                       "WHERE exa_sndid = ? AND exa_rcvid = ? AND exa_doc = ? AND exa_key = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass)) {
        con.setAutoCommit(false);

        try (PreparedStatement selectStmt = con.prepareStatement(selectSql);
             PreparedStatement updateStmt = con.prepareStatement(updateSql)) {

            selectStmt.setString(1, sndid);
            selectStmt.setString(2, rcvid);
            selectStmt.setString(3, doctype);
            selectStmt.setString(4, key);

            try (ResultSet res = selectStmt.executeQuery()) {
                while (res.next()) {
                    nbr = res.getInt("num") + 1;
                }
            }

            updateStmt.setString(1, String.valueOf(nbr));
            updateStmt.setString(2, sndid);
            updateStmt.setString(3, rcvid);
            updateStmt.setString(4, doctype);
            updateStmt.setString(5, key);
            updateStmt.executeUpdate();

            con.commit();
        } catch (Exception innerEx) {
            con.rollback();
            throw innerEx;
        } finally {
            con.setAutoCommit(true);
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return nbr;
}

    
    public static String[] getEDI997SystemDefaults() {
    String[] mystring = new String[15];
    String selectSql = "SELECT edi_sndisa, edi_sndq, edi_sndgs, edi_rcvisa, edi_rcvq, edi_rcvgs, " +
                       "edi_eledelim, edi_segdelim, edi_subdelim, edi_filepath, edi_fileprefix, edi_filesuffix, " +
                       "edi_version, edi_supcode, edi_dir " +
                       "FROM edi_mstr WHERE edi_id = ? AND edi_doc = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, OVData.getDefaultSite());
        selectStmt.setString(2, "997");

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                mystring[0] = res.getString("edi_sndisa");
                mystring[1] = res.getString("edi_sndq");
                mystring[2] = res.getString("edi_sndgs");
                mystring[3] = res.getString("edi_rcvisa");
                mystring[4] = res.getString("edi_rcvq");
                mystring[5] = res.getString("edi_rcvgs");
                mystring[6] = res.getString("edi_eledelim");
                mystring[7] = res.getString("edi_segdelim");
                mystring[8] = res.getString("edi_subdelim");
                mystring[9] = res.getString("edi_filepath");
                mystring[10] = res.getString("edi_fileprefix");
                mystring[11] = res.getString("edi_filesuffix");
                mystring[12] = res.getString("edi_version");
                mystring[13] = res.getString("edi_supcode");
                mystring[14] = res.getString("edi_dir");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}
    
    public static String getEDIMap(String doctype, String sndid, String rcvid) {
    String mystring = "";
    String selectSql = "SELECT edi_map FROM edi_mstr WHERE edi_doc = ? AND edi_sndgs = ? AND edi_rcvgs = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, doctype);
        selectStmt.setString(2, sndid);
        selectStmt.setString(3, rcvid);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                mystring = res.getString("edi_map");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}

    public static String getEDIMap(String doctype, String structure, String sndid, String rcvid) {
    String mystring = "";
    String selectSql = "SELECT edi_map FROM edi_mstr WHERE edi_doc = ? AND edi_ifs = ? AND edi_sndgs = ? AND edi_rcvgs = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, doctype);
        selectStmt.setString(2, structure);
        selectStmt.setString(3, sndid);
        selectStmt.setString(4, rcvid);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                mystring = res.getString("edi_map");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}

    public static String[] getDFSFileType(String id) {
    String[] r = new String[7];
    String selectSql = "SELECT dfs_id, dfs_desc, dfs_version, dfs_doctype, dfs_filetype, dfs_delimiter, dfs_misc " +
                       "FROM dfs_mstr WHERE dfs_id = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, id);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                r[0] = res.getString("dfs_id");
                r[1] = res.getString("dfs_desc");
                r[2] = res.getString("dfs_version");
                r[3] = res.getString("dfs_doctype");
                r[4] = res.getString("dfs_filetype");
                r[5] = res.getString("dfs_delimiter");
                r[6] = res.getString("dfs_misc");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return r;
}

    public static String[] getDFSInfoFromDocRecon(String id) {
    String[] r = new String[7];
    String selectSql = "SELECT dfs_id, dfs_desc, dfs_version, dfs_doctype, dfs_filetype, dfs_delimiter, dfs_misc " +
                       "FROM dfs_mstr " +
                       "INNER JOIN edi_doc ON edd_subtype = dfs_id " +
                       "WHERE edd_id = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, id);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                r[0] = res.getString("dfs_id");
                r[1] = res.getString("dfs_desc");
                r[2] = res.getString("dfs_version");
                r[3] = res.getString("dfs_doctype");
                r[4] = res.getString("dfs_filetype");
                r[5] = res.getString("dfs_delimiter");
                r[6] = res.getString("dfs_misc");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return r;
}

    
    public static String getEDICustDir(String doctype, String sndid, String rcvid) {
    String mystring = "";
    String selectSql = "SELECT edi_filepath FROM edi_mstr WHERE edi_sndgs = ? AND edi_rcvgs = ? AND edi_doc = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, sndid);
        selectStmt.setString(2, rcvid);
        selectStmt.setString(3, doctype);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                mystring = res.getString("edi_filepath");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}
    
    public static String getEDIFuncAck(String doctype, String sndid, String rcvid) {
    String mystring = "";
    String selectSql = "SELECT edi_fa_required FROM edi_mstr WHERE edi_sndgs = ? AND edi_rcvgs = ? AND edi_doc = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, sndid);
        selectStmt.setString(2, rcvid);
        selectStmt.setString(3, doctype);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                mystring = res.getString("edi_fa_required");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}
          
    public static ArrayList<String> getEDIUniqueTPID() {
    ArrayList<String> mylist = new ArrayList<>();
    String selectSql = "SELECT edi_sndisa FROM edi_mstr GROUP BY edi_sndisa ORDER BY edi_sndisa";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            mylist.add(res.getString("edi_sndisa"));
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mylist;
}

    public static ArrayList<String> getEDIPartnerDocIDs() {
    ArrayList<String> mylist = new ArrayList<>();
    String selectSql = "SELECT edi_id FROM edi_mstr GROUP BY edi_id ORDER BY edi_id";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            mylist.add(res.getString("edi_id"));
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mylist;
}

    public static ArrayList<String[]> getEDIPartnerDocSet(String id) {
    ArrayList<String[]> mylist = new ArrayList<>();
    String selectSql = "SELECT edi_id, edi_doc, edi_sndgs, edi_rcvgs FROM edi_mstr WHERE edi_id = ? ORDER BY edi_id";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, id);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                mylist.add(new String[]{
                    res.getString("edi_id"),
                    res.getString("edi_doc"),
                    res.getString("edi_sndgs"),
                    res.getString("edi_rcvgs")
                });
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mylist;
}

    public static ArrayList<String> getEDIInvoices(String fromnbr, String tonbr, String fromdate, String todate, boolean override) {
    ArrayList<String> mylist = new ArrayList<>();
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getEDIInvoices"});
        list.add(new String[]{"param1", fromnbr});
        list.add(new String[]{"param2", tonbr});
        list.add(new String[]{"param3", fromdate});
        list.add(new String[]{"param4", todate});
        list.add(new String[]{"param5", BlueSeerUtils.boolToString(override)});
        try {
            return jsonToArrayListString(sendServerPost(list, "", null, "dataServEDI"));
        } catch (IOException ex) {
            bslog(ex);
            return mylist;
        }
    }

    String selectSql = "SELECT sh_id FROM ship_mstr " +
                       "INNER JOIN cm_mstr ON cm_code = sh_cust " +
                       "WHERE sh_id >= ? AND sh_id <= ? " +
                       "AND sh_confdate >= ? AND sh_confdate <= ? " +
                       "AND sh_status = '1' AND cm_is810export = '1'" +
                       (override ? "" : " AND sh_export_810 = '0'");

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, fromnbr);
        selectStmt.setString(2, tonbr);
        selectStmt.setString(3, fromdate);
        selectStmt.setString(4, todate);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                mylist.add(res.getString("sh_id"));
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mylist;
}

    
    public static ArrayList<String> getEDIInvoicesAutoExport() {
    ArrayList<String> mylist = new ArrayList<>();
    String selectSql = "SELECT sh_id FROM ship_mstr " +
                       "INNER JOIN cm_mstr ON cm_code = sh_cust " +
                       "WHERE sh_export_810 = '0' AND sh_status = '1' AND cm_is810export = '1'";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            mylist.add(res.getString("sh_id"));
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mylist;
}

    
    public static ArrayList<String> getEDIASNs(String fromnbr, String tonbr, String fromdate, String todate, boolean override) {
    ArrayList<String> mylist = new ArrayList<>();
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getEDIASNs"});
        list.add(new String[]{"param1", fromnbr});
        list.add(new String[]{"param2", tonbr});
        list.add(new String[]{"param3", fromdate});
        list.add(new String[]{"param4", todate});
        list.add(new String[]{"param5", BlueSeerUtils.boolToString(override)});
        try {
            return jsonToArrayListString(sendServerPost(list, "", null, "dataServEDI"));
        } catch (IOException ex) {
            bslog(ex);
            return mylist;
        }
    }

    String selectSql = "SELECT sh_id FROM ship_mstr " +
                       "INNER JOIN cm_mstr ON cm_code = sh_cust " +
                       "WHERE sh_id >= ? AND sh_id <= ? " +
                       "AND sh_char2 = '1' AND cm_is856export = '1'" +
                       (override ? "" : " AND sh_export_856 = '0'");

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, fromnbr);
        selectStmt.setString(2, tonbr);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                mylist.add(res.getString("sh_id"));
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mylist;
}

        
    public static ArrayList<String> getEDIASNsAutoExport() {
    ArrayList<String> mylist = new ArrayList<>();
    String selectSql = "SELECT sh_id FROM ship_mstr " +
                       "INNER JOIN cm_mstr ON cm_code = sh_cust " +
                       "WHERE sh_export_856 = 0 AND sh_char2 = 1 AND cm_is856export = 1";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            mylist.add(res.getString("sh_id"));
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mylist;
}

        
    public static ArrayList<String> getEDIPOs(String fromnbr, String tonbr, String fromdate, String todate, boolean override) {
    ArrayList<String> mylist = new ArrayList<>();
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getEDIPOs"});
        list.add(new String[]{"param1", fromnbr});
        list.add(new String[]{"param2", tonbr});
        list.add(new String[]{"param3", fromdate});
        list.add(new String[]{"param4", todate});
        list.add(new String[]{"param5", BlueSeerUtils.boolToString(override)});
        try {
            return jsonToArrayListString(sendServerPost(list, "", null, "dataServEDI"));
        } catch (IOException ex) {
            bslog(ex);
            return mylist;
        }
    }

    String selectSql = "SELECT po_nbr FROM po_mstr " +
                       "INNER JOIN vd_mstr ON vd_addr = po_vend " +
                       "WHERE po_nbr >= ? AND po_nbr <= ? " +
                       "AND po_ord_date >= ? AND po_ord_date <= ? " +
                       "AND po_confirm = 1 AND vd_is850export = 1" +
                       (override ? "" : " AND po_export_850 = 0");

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, fromnbr);
        selectStmt.setString(2, tonbr);
        selectStmt.setString(3, fromdate);
        selectStmt.setString(4, todate);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                mylist.add(res.getString("po_nbr"));
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mylist;
}


    public static ArrayList<String> getEDIACKs(String fromnbr, String tonbr, String fromdate, String todate, boolean override) {
    ArrayList<String> mylist = new ArrayList<>();
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getEDIACKs"});
        list.add(new String[]{"param1", fromnbr});
        list.add(new String[]{"param2", tonbr});
        list.add(new String[]{"param3", fromdate});
        list.add(new String[]{"param4", todate});
        list.add(new String[]{"param5", BlueSeerUtils.boolToString(override)});
        try {
            return jsonToArrayListString(sendServerPost(list, "", null, "dataServEDI"));
        } catch (IOException ex) {
            bslog(ex);
            return mylist;
        }
    }

    String selectSql = "SELECT so_nbr FROM so_mstr " +
                       "INNER JOIN cm_mstr ON cm_code = so_cust " +
                       "WHERE so_nbr >= ? AND so_nbr <= ? " +
                       "AND so_ord_date >= ? AND so_ord_date <= ? " +
                       "AND so_confirm = 1 AND cm_is855export = 1" +
                       (override ? "" : " AND so_export_855 = 0 ");

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, fromnbr);
        selectStmt.setString(2, tonbr);
        selectStmt.setString(3, fromdate);
        selectStmt.setString(4, todate);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                mylist.add(res.getString("so_nbr"));
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mylist;
}

    
    public static ArrayList<String> getEDIACKsAutoExport() {
    ArrayList<String> mylist = new ArrayList<>();
    String selectSql = "SELECT so_nbr FROM so_mstr " +
                       "INNER JOIN cm_mstr ON cm_code = so_cust " +
                       "WHERE so_export_855 = '0' AND so_confirm = '1' AND cm_is855export = '1'";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            mylist.add(res.getString("so_nbr"));
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mylist;
}

        
    
    public static void updateEDIPOStatus(String po) {
    String updateSql = "UPDATE po_mstr SET po_export_850 = 1 WHERE po_nbr = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement updateStmt = con.prepareStatement(updateSql)) {

        updateStmt.setString(1, po);
        updateStmt.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

    public static void updateEDIPOStatus(ArrayList<String> orders) {
    String updateSql = "UPDATE po_mstr SET po_export_850 = 1 WHERE po_nbr = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement updateStmt = con.prepareStatement(updateSql)) {

        for (String x : orders) {
            updateStmt.setString(1, x);
            updateStmt.addBatch();
        }
        updateStmt.executeBatch();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

    public static void updateEDIASNStatus(String shipper) {
    String updateSql = "UPDATE ship_mstr SET sh_export_856 = 1 WHERE sh_id = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement updateStmt = con.prepareStatement(updateSql)) {

        updateStmt.setString(1, shipper);
        updateStmt.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

    public static void updateEDIASNStatus(String shipper, String status) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "updateEDIASNStatus"});
        list.add(new String[]{"param1", shipper});
        list.add(new String[]{"param2", status});
        try {
            sendServerPost(list, "", null, "dataServEDI");
            return;
        } catch (IOException ex) {
            bslog(ex);
            return;
        }
    }

    String updateSql = "UPDATE ship_mstr SET sh_export_856 = ? WHERE sh_id = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement updateStmt = con.prepareStatement(updateSql)) {

        updateStmt.setInt(1, status.isEmpty() ? 0 : Integer.parseInt(status.trim()));
        updateStmt.setString(2, shipper);
        updateStmt.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

    
    public static void updateEDIASNStatus(ArrayList<String> shippers) {
    String updateSql = "UPDATE ship_mstr SET sh_export_856 = 1 WHERE sh_id = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement updateStmt = con.prepareStatement(updateSql)) {

        for (String s : shippers) {
            updateStmt.setString(1, s);
            updateStmt.addBatch();
        }
        updateStmt.executeBatch();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

    
    public static void updateEDIOrderStatus(String order) {
    String updateSql = "UPDATE so_mstr SET so_export_855 = 1 WHERE so_nbr = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement updateStmt = con.prepareStatement(updateSql)) {

        updateStmt.setString(1, order);
        updateStmt.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

    public static void updateEDIOrderStatus(ArrayList<String> orders) {
    String updateSql = "UPDATE so_mstr SET so_export_855 = 1 WHERE so_nbr = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement updateStmt = con.prepareStatement(updateSql)) {

        for (String x : orders) {
            updateStmt.setString(1, x);
            updateStmt.addBatch();
        }
        updateStmt.executeBatch();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

    public static void updateEDIInvoiceStatus(String shipper) {
    String updateSql = "UPDATE ship_mstr SET sh_export_810 = 1 WHERE sh_id = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement updateStmt = con.prepareStatement(updateSql)) {

        updateStmt.setString(1, shipper);
        updateStmt.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

    public static void updateEDIInvoiceStatus(ArrayList<String> shippers) {
    String updateSql = "UPDATE ship_mstr SET sh_export_810 = 1 WHERE sh_id = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement updateStmt = con.prepareStatement(updateSql)) {

        for (String s : shippers) {
            updateStmt.setString(1, s);
            updateStmt.addBatch();
        }
        updateStmt.executeBatch();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

    public static ArrayList<String> getEDIPartners() {
    ArrayList<String> mylist = new ArrayList<>();
    String selectSql = "SELECT edp_id FROM edp_partner ORDER BY edp_id";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            mylist.add(res.getString("edp_id"));
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mylist;
}

    public static ArrayList<String> getEDITradeIDs() {
    ArrayList<String> mylist = new ArrayList<>();
    String selectSql = "SELECT edpd_alias FROM edpd_partner ORDER BY edpd_alias";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            mylist.add(res.getString("edpd_alias"));
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mylist;
}

    
    public static String getEDIPartnerFromAlias(String alias) {
    String x = "";
    String selectSql = "SELECT edp_id FROM edp_partner " +
                       "INNER JOIN edpd_partner ON edpd_parent = edp_id " +
                       "WHERE edpd_alias = ? ORDER BY edp_id";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, alias);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                x = res.getString("edp_id");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return x;
}

public static String getEDIPartnerDesc(String code) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getEDIPartnerDesc"});
        list.add(new String[]{"param1", code});
        try {
            return sendServerPost(list, "", null, "dataServEDI");
        } catch (IOException ex) {
            bslog(ex);
            return null;
        }
    }

    String x = "";
    String selectSql = "SELECT edp_desc FROM edp_partner WHERE edp_id = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, code);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                x = res.getString("edp_desc");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return x;
}

public static String getEDIPartnerSite(String code) {
    String x = "";
    String selectSql = "SELECT edp_site FROM edp_partner WHERE edp_id = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, code);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                x = res.getString("edp_site");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return x;
}

public static String getEDIXrefIn(String bsgs, String tpgs, String editype, String addrcode) {
    String mystring = "";
    String selectSql = "SELECT exr_bsaddr FROM edi_xref WHERE exr_bsgs = ? AND exr_tpgs = ? AND exr_tpaddr = ? AND exr_type = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, bsgs);
        selectStmt.setString(2, tpgs);
        selectStmt.setString(3, addrcode);
        selectStmt.setString(4, editype);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                mystring = res.getString("exr_bsaddr");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}

public static String[] getEDIXrefOut(String bsaddr, String editype) {
    String[] mystring = new String[]{"", "", "", "", ""};
    String selectSql = "SELECT exr_bsgs, exr_tpgs, exr_tpaddr, exr_bsaddr, exr_type FROM edi_xref WHERE exr_bsaddr = ? AND exr_type = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, bsaddr);
        selectStmt.setString(2, editype);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                mystring[0] = res.getString("exr_bsgs");
                mystring[1] = res.getString("exr_tpgs");
                mystring[2] = res.getString("exr_tpaddr");
                mystring[3] = res.getString("exr_bsaddr");
                mystring[4] = res.getString("exr_type");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}

public static boolean hasEDIXref(String bsaddr, String editype) {
    boolean has = false;
    String selectSql = "SELECT 1 FROM edi_xref WHERE exr_bsaddr = ? AND exr_type = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, bsaddr);
        selectStmt.setString(2, editype);

        try (ResultSet res = selectStmt.executeQuery()) {
            if (res.next()) {
                has = true;
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return has;
}

    
    public static String getBSDocTypeFromStds(String invalue) {
    String x = "??";
    String selectSql = "SELECT eds_bsdoc FROM edi_stds WHERE eds_doc = ? ORDER BY eds_bsdoc";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, invalue);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                x = res.getString("eds_bsdoc");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return x;
}

public static String getEDIDocTypeFromStds(String gs) {
    String x = "??";
    String selectSql = "SELECT eds_doc FROM edi_stds WHERE eds_gs = ? ORDER BY eds_gs";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, gs);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                x = res.getString("eds_doc");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return x;
}

public static String getBSDocTypeFromGSStds(String gs) {
    String x = "??";
    String selectSql = "SELECT eds_bsdoc FROM edi_stds WHERE eds_gs = ? ORDER BY eds_gs";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, gs);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                x = res.getString("eds_bsdoc");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return x;
}

public static String getEDIGSTypeFromStds(String doc) {
    String x = "??";
    String selectSql = "SELECT eds_gs FROM edi_stds WHERE eds_doc = ? ORDER BY eds_doc";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, doc);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                x = res.getString("eds_gs");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return x;
}

public static String getEDIGSTypeFromBSDoc(String doc) {
    String x = "??";
    String selectSql = "SELECT eds_gs FROM edi_stds WHERE eds_bsdoc = ? ORDER BY eds_bsdoc";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, doc);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                x = res.getString("eds_gs");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return x;
}

public static String getEDIDocTypeFromBSDoc(String doc) {
    String x = "??";
    String selectSql = "SELECT eds_doc FROM edi_stds WHERE eds_bsdoc = ? ORDER BY eds_bsdoc";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, doc);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                x = res.getString("eds_doc");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return x;
}

public static HashMap<String, String> getEDIStds() {
    HashMap<String, String> hm = new HashMap<>();
    String selectSql = "SELECT eds_bsdoc, eds_doc FROM edi_stds ORDER BY eds_bsdoc";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            hm.put(res.getString("eds_bsdoc"), res.getString("eds_doc"));
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return hm;
}

    
    public static char[] readEDIRawFileIntoCbuf(Path filepath) {
        char[] cbuf = null;
        try {
            File file = filepath.toFile();
               if (! file.exists()) {
                 return null;
               }
            BufferedReader reader = new BufferedReader(new InputStreamReader(new BufferedInputStream(new FileInputStream(file))));
            cbuf = new char[(int) file.length()];
            reader.read(cbuf,0,cbuf.length); 
            reader.close();
        } catch (IOException ex) {
            bslog(ex);
        }
       return cbuf;
    }
      
    public static ArrayList<String> readEDIRawFile(String filename, String dir, boolean wholefile, String beg, String end, String seg) throws MalformedURLException, SmbException, UnknownHostException, IOException {
       ArrayList<String> segments = new ArrayList<String>();
       
       if (bsmf.MainFrame.remoteDB && ! bsmf.MainFrame.isSSHConnected) {
            ArrayList<String[]> list = new ArrayList<>();
            list.add(new String[]{"id", "readEDIRawFile"});
            list.add(new String[]{"param1", filename});
            list.add(new String[]{"param2", dir});
            list.add(new String[]{"param3", BlueSeerUtils.boolToString(wholefile)});
            list.add(new String[]{"param4", beg});
            list.add(new String[]{"param5", end});
            list.add(new String[]{"param6", seg});
            try {
                return jsonToArrayListString(sendServerPost(list, "", null, "dataServEDI"));
            } catch (IOException ex) {
                bslog(ex);
                return null;
            }
        }
       
       
       String path = dir + "/" + filename; 
      
       
       if (OVData.getSystemFileServerType().equals("S")) {  // if Samba type
           NtlmPasswordAuthentication auth = NtlmPasswordAuthentication.ANONYMOUS;
           SmbFile smbfile = new SmbFile(path, auth);
               if (! smbfile.exists()) {
                 bsmf.MainFrame.show("File is unavailable (samba)");
                 return segments;
               }
           BufferedReader reader = new BufferedReader(new InputStreamReader(new BufferedInputStream(new SmbFileInputStream(smbfile))));
           char[] cbuf = new char[(int) smbfile.length()];
           reader.read(cbuf,0,cbuf.length); 
           reader.close();
           segments = EDData.parseFile(cbuf, smbfile.getName());
       } else {
           
           String DOC = "";
          
       
           File file = new File(path);
           long max = file.length();
               if (! file.exists()) {
                 bsmf.MainFrame.show("File is unavailable: " + path);
                 return segments;
               }
           
           int diff = (Integer.valueOf(end) - Integer.valueOf(beg));
           if (wholefile || end.equals("0")) {
               beg = "0";
               diff = (int) max;
           }
           byte[] bytesRead = new byte[diff]; 
           RandomAccessFile rf = new RandomAccessFile(path, "r");
           rf.seek(Integer.parseInt(beg));
           rf.read(bytesRead);
	   DOC = new String(bytesRead); 
           rf.close();
        
           
           String delim = "";
           int x = 10;
           if (! seg.isBlank()) {
               x = Integer.parseInt(seg);
           }
           delim = String.valueOf((char) x);
           delim = EDI.escapeDelimiter(delim);
          
	   
           String[] sarr = DOC.split(delim, -1);
           
           for (int i = 0; i < sarr.length; i++) {
           segments.add(sarr[i]);
           }
       }
       return segments;
    }
    
    
    public static String getAS2url() {
    String mystring = "";
    String selectSql = "SELECT edic_as2url FROM edi_ctrl";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            mystring = res.getString("edic_as2url");
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}

    public static String getSystemEncKey() {
    String mystring = "";
    String selectSql = "SELECT edic_enckey FROM edi_ctrl";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            mystring = res.getString("edic_enckey");
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}

    public static String getSystemEncKeyAlt(String id) {
    String mystring = "";
    String sysoverride = "";
    String as2Sql = "SELECT as2_sysenccert, as2_syscert_bool FROM as2_mstr WHERE as2_id = ?";
    String ctrlSql = "SELECT edic_enckey FROM edi_ctrl";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement as2Stmt = con.prepareStatement(as2Sql)) {

        as2Stmt.setString(1, id);

        try (ResultSet res = as2Stmt.executeQuery()) {
            while (res.next()) {
                mystring = res.getString("as2_sysenccert");
                sysoverride = res.getString("as2_syscert_bool");
            }
        }

        if ("1".equals(sysoverride) || mystring == null || mystring.isBlank()) {
            try (PreparedStatement ctrlStmt = con.prepareStatement(ctrlSql);
                 ResultSet res = ctrlStmt.executeQuery()) {
                while (res.next()) {
                    mystring = res.getString("edic_enckey");
                }
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}

    public static String getSystemSignKey() {
    String mystring = "";
    String selectSql = "SELECT edic_signkey FROM edi_ctrl";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            mystring = res.getString("edic_signkey");
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}

    public static String getSystemSignKeyAlt(String id) {
    String mystring = "";
    String sysoverride = "";
    String as2Sql = "SELECT as2_syssigncert, as2_syscert_bool FROM as2_mstr WHERE as2_id = ?";
    String ctrlSql = "SELECT edic_signkey FROM edi_ctrl";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement as2Stmt = con.prepareStatement(as2Sql)) {

        as2Stmt.setString(1, id);

        try (ResultSet res = as2Stmt.executeQuery()) {
            while (res.next()) {
                mystring = res.getString("as2_syssigncert");
                sysoverride = res.getString("as2_syscert_bool");
            }
        }

        if ("1".equals(sysoverride) || mystring == null || mystring.isBlank()) {
            try (PreparedStatement ctrlStmt = con.prepareStatement(ctrlSql);
                 ResultSet res = ctrlStmt.executeQuery()) {
                while (res.next()) {
                    mystring = res.getString("edic_signkey");
                }
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}

    
    public static String getEDIOutDir() {
    String mystring = "";
    String selectSql = "SELECT edic_outdir FROM edi_ctrl";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            mystring = res.getString("edic_outdir");
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}

public static String getEDIBatchDir() {
    String mystring = "";
    String selectSql = "SELECT edic_batch FROM edi_ctrl";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            mystring = res.getString("edic_batch");
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}

public static String getEDIStructureDir() {
    String mystring = "";
    String selectSql = "SELECT edic_structure FROM edi_ctrl";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            mystring = res.getString("edic_structure");
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}

public static String getEDIMapDir() {
    String mystring = "";
    String selectSql = "SELECT edic_mapdir FROM edi_ctrl";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            mystring = res.getString("edic_mapdir");
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}

public static String getEDIInDir() {
    String mystring = "";
    String selectSql = "SELECT edic_indir FROM edi_ctrl";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            mystring = res.getString("edic_indir");
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}

public static String getEDIInArch() {
    String mystring = "";
    String selectSql = "SELECT edic_inarch FROM edi_ctrl";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            mystring = res.getString("edic_inarch");
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}

public static String getEDIErrorDir() {
    String mystring = "";
    String selectSql = "SELECT edic_errordir FROM edi_ctrl";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            mystring = res.getString("edic_errordir");
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}

public static String getEDIOutArch() {
    String mystring = "";
    String selectSql = "SELECT edic_outarch FROM edi_ctrl";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            mystring = res.getString("edic_outarch");
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return mystring;
}

public static boolean isEDIArchFlag() {
    boolean isArchive = true;
    String selectSql = "SELECT edic_archyesno FROM edi_ctrl";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            isArchive = BlueSeerUtils.ConvertStringToBool(res.getString("edic_archyesno"));
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return isArchive;
}

public static boolean isEDIDeleteFlag() {
    boolean isDelete = true;
    String selectSql = "SELECT edic_delete FROM edi_ctrl";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         ResultSet res = selectStmt.executeQuery()) {

        while (res.next()) {
            isDelete = BlueSeerUtils.ConvertStringToBool(res.getString("edic_delete"));
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return isDelete;
}

      
    public static void updateEDILogWith997(ArrayList<String> docs, String ackdoctype, String ackgsctrlnum, String[] control) {
    String updateSql = "UPDATE edi_log SET elg_ack = 1, elg_ackfile = ? " +
                       "WHERE elg_gsctrlnum = ? AND elg_stctrlnum = ? AND elg_doc = ? AND elg_dir = 1";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement updateStmt = con.prepareStatement(updateSql)) {

        for (String doc : docs) {
            updateStmt.setString(1, control[3]);
            updateStmt.setString(2, ackgsctrlnum);
            updateStmt.setString(3, doc);
            updateStmt.setString(4, ackdoctype);
            updateStmt.addBatch();
        }
        updateStmt.executeBatch();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}
  
      
    public static void writeEDILog(String[] control, String severity, String message) {
    String sqlInsert = "INSERT INTO edi_log (elg_comkey, elg_idxnbr, elg_severity, elg_desc, elg_isa, elg_doc, " +
                       "elg_map, elg_file, elg_batch, elg_ctrlnum, elg_gsctrlnum, elg_stctrlnum, elg_ref, elg_site) " +
                       "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sqlInsert)) {

        String desc = (message != null && message.length() > 500) ? message.substring(0, 500) : message;
        int comkey = (control[22] == null || control[22].isBlank()) ? 0 : Integer.parseInt(control[22].trim());

        ps.setInt(1, comkey);
        ps.setString(2, control[16]);
        ps.setString(3, severity);
        ps.setString(4, desc);
        ps.setString(5, control[0]);
        ps.setString(6, control[1]);
        ps.setString(7, control[2]);
        ps.setString(8, control[3]);
        ps.setString(9, control[24]);
        ps.setString(10, control[4]);
        ps.setString(11, control[5]);
        ps.setString(12, control[6]);
        ps.setString(13, control[7]);
        ps.setString(14, control[39]);
        ps.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

public static void writeEDILogMulti(String[] control, ArrayList<String[]> messages) {
    String sqlInsert = "INSERT INTO edi_log (elg_comkey, elg_idxnbr, elg_severity, elg_desc, elg_isa, elg_doc, " +
                       "elg_map, elg_file, elg_batch, elg_ctrlnum, elg_gsctrlnum, elg_stctrlnum, elg_ref, elg_site) " +
                       "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sqlInsert)) {

        int comkey = (control[22] == null || control[22].isBlank()) ? 0 : Integer.parseInt(control[22].trim());

        for (String[] s : messages) {
            String desc = (s[1] != null && s[1].length() > 500) ? s[1].substring(0, 500) : s[1];

            ps.setInt(1, comkey);
            ps.setString(2, control[16]);
            ps.setString(3, s[0]);
            ps.setString(4, desc);
            ps.setString(5, control[0]);
            ps.setString(6, control[1]);
            ps.setString(7, control[2]);
            ps.setString(8, control[3]);
            ps.setString(9, control[24]);
            ps.setString(10, control[4]);
            ps.setString(11, control[5]);
            ps.setString(12, control[6]);
            ps.setString(13, control[7]);
            ps.setString(14, control[39]);
            ps.addBatch();
        }
        ps.executeBatch();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

public static void writeFTPLogMulti(ArrayList<String[]> messages, ftp_mstr ftpm) {
    String sqlInsert = "INSERT INTO ftp_log (ftpl_clientid, ftpl_batch, ftpl_status, ftpl_messg, ftpl_type, ftpl_site, ftpl_mflag) " +
                       "VALUES (?, ?, ?, ?, ?, ?, ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sqlInsert)) {

        String hextimestamp = Long.toHexString(System.currentTimeMillis());
        String type = "1".equals(ftpm.ftp_sftp()) ? "sftp" : "ftp";
        int mflag = "1".equals(ftpm.ftp_email()) ? 0 : 1;

        for (String[] s : messages) {
            String messg = (s[1] != null && s[1].length() > 500) ? s[1].substring(0, 500) : s[1];

            ps.setString(1, ftpm.ftp_id());
            ps.setString(2, hextimestamp);
            ps.setString(3, s[0]);
            ps.setString(4, messg);
            ps.setString(5, type);
            ps.setString(6, ftpm.ftp_site());
            ps.setInt(7, mflag);
            ps.addBatch();
        }
        ps.executeBatch();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

    
    public static void writeEDIFileLog(String[] control) {
    String sqlInsert = "INSERT INTO edi_file (edf_comkey, edf_file, edf_batch, edf_dir, edf_status, edf_site) " +
                       "VALUES (?, ?, ?, ?, 'info', ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(sqlInsert)) {

        int comkey = (control[22] == null || control[22].isBlank()) ? 0 : Integer.parseInt(control[22].trim());

        ps.setInt(1, comkey);
        ps.setString(2, control[3]);
        ps.setString(3, control[24]);
        ps.setString(4, control[26]);
        ps.setString(5, control[39]);
        ps.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

public static void updateEDIFileLogStatus(String comkey, String sender, String filetype, String doctype) {
    String x = "success";
    String selectSql = "SELECT elg_severity FROM edi_log WHERE elg_comkey = ? ORDER BY elg_id";
    String updateSql = "UPDATE edi_file SET edf_status = ?, edf_partner = ?, edf_filetype = ?, edf_doctype = ? " +
                       "WHERE edf_comkey = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql);
         PreparedStatement updateStmt = con.prepareStatement(updateSql)) {

        int comkeyInt = (comkey == null || comkey.isBlank()) ? 0 : Integer.parseInt(comkey.trim());
        selectStmt.setInt(1, comkeyInt);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                String sev = res.getString("elg_severity");
                if (sev != null) {
                    if ("error".equalsIgnoreCase(sev)) {
                        x = "error";
                    }
                    if ("success".equalsIgnoreCase(sev)) {
                        x = "success";
                    }
                }
            }
        }

        updateStmt.setString(1, x);
        updateStmt.setString(2, sender);
        updateStmt.setString(3, filetype);
        updateStmt.setString(4, doctype);
        updateStmt.setInt(5, comkeyInt);
        updateStmt.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

public static void updateEDIFileLogStatusManual(String comkey) {
    String updateSql = "UPDATE edi_file SET edf_status = 'success' WHERE edf_comkey = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement updateStmt = con.prepareStatement(updateSql)) {

        int comkeyInt = (comkey == null || comkey.isBlank()) ? 0 : Integer.parseInt(comkey.trim());
        updateStmt.setInt(1, comkeyInt);
        updateStmt.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

public static void deleteAS2attribute(String as2id, String metatype, String key) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "deleteAS2attribute"});
        list.add(new String[]{"param1", as2id});
        list.add(new String[]{"param2", metatype});
        list.add(new String[]{"param3", key});
        try {
            sendServerPost(list, "", null, "dataServEDI");
            return;
        } catch (IOException ex) {
            bslog(ex);
            return;
        }
    }

    String deleteSql = "DELETE FROM as2_meta WHERE as2m_id = ? AND as2m_type = ? AND as2m_key = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement deleteStmt = con.prepareStatement(deleteSql)) {

        deleteStmt.setString(1, as2id);
        deleteStmt.setString(2, metatype);
        deleteStmt.setString(3, key);
        deleteStmt.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

public static String getEDIBatchFromedi_file(String comkey) {
    if (bsmf.MainFrame.remoteDB && !bsmf.MainFrame.isSSHConnected) {
        ArrayList<String[]> list = new ArrayList<>();
        list.add(new String[]{"id", "getEDIBatchFromedi_file"});
        list.add(new String[]{"param1", comkey});
        try {
            return sendServerPost(list, "", null, "dataServEDI");
        } catch (IOException ex) {
            bslog(ex);
            return null;
        }
    }

    String x = "";
    String selectSql = "SELECT edf_batch FROM edi_file WHERE edf_comkey = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        int comkeyInt = (comkey == null || comkey.isBlank()) ? 0 : Integer.parseInt(comkey.trim());
        selectStmt.setInt(1, comkeyInt);

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                x = res.getString("edf_batch");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return x;
}

public static String[] getEDI_IDXinfo(String key, String tablefield) {
    String[] x = new String[]{"", "", "", "", "", ""};
    String whereCol = "edx_comkey".equals(tablefield) ? "edx_comkey" : "edx_id";
    String selectSql = "SELECT edx_isastart, edx_isaend, edx_docstart, edx_docend, edx_segdelim, edx_ackfile " +
                       "FROM edi_idx WHERE " + whereCol + " = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        if ("edx_comkey".equals(tablefield)) {
            int keyInt = (key == null || key.isBlank()) ? 0 : Integer.parseInt(key.trim());
            selectStmt.setInt(1, keyInt);
        } else {
            selectStmt.setString(1, key);
        }

        try (ResultSet res = selectStmt.executeQuery()) {
            while (res.next()) {
                x[0] = res.getString("edx_isastart");
                x[1] = res.getString("edx_isaend");
                x[2] = res.getString("edx_docstart");
                x[3] = res.getString("edx_docend");
                x[4] = res.getString("edx_segdelim");
                x[5] = res.getString("edx_ackfile");
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return x;
}

    public static void getEDIIDXmail() {
    if (!"1".equals(OVData.getSysMetaValue("system", "emailkey", "edimail"))) {
        return;
    }

    String selectIdxSql = "SELECT edx_id, edx_indoctype, edx_sender, edx_receiver, edx_outdoctype, " +
                          "edx_ref, edx_status, edx_site, edx_ts FROM edi_idx WHERE edx_mflag = 0";
    String selectMstrSql = "SELECT edi_mflag FROM edi_mstr WHERE edi_sndgs = ? AND edi_rcvgs = ? AND edi_doc = ?";
    String updateIdxSql = "UPDATE edi_idx SET edx_mflag = 1 WHERE edx_id = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectIdxStmt = con.prepareStatement(selectIdxSql);
         PreparedStatement selectMstrStmt = con.prepareStatement(selectMstrSql);
         PreparedStatement updateIdxStmt = con.prepareStatement(updateIdxSql)) {

        ArrayList<String[]> list = new ArrayList<>();
        try (ResultSet res = selectIdxStmt.executeQuery()) {
            while (res.next()) {
                list.add(new String[]{
                    res.getString("edx_id"),
                    res.getString("edx_sender"),
                    res.getString("edx_receiver"),
                    res.getString("edx_indoctype"),
                    res.getString("edx_outdoctype"),
                    res.getString("edx_ref"),
                    res.getString("edx_status"),
                    res.getString("edx_site"),
                    res.getString("edx_ts")
                });
            }
        }

        if (list.isEmpty()) {
            return;
        }

        ArrayList<String[]> maillist = new ArrayList<>();
        for (String[] s : list) {
            selectMstrStmt.setString(1, s[1]);
            selectMstrStmt.setString(2, s[2]);
            selectMstrStmt.setString(3, s[3]);

            try (ResultSet res = selectMstrStmt.executeQuery()) {
                while (res.next()) {
                    if (res.getInt("edi_mflag") == 1) {
                        maillist.add(s);
                    }
                }
            }
        }

        if (maillist.isEmpty()) {
            return;
        }

        for (String[] s : list) {
            updateIdxStmt.setInt(1, Integer.parseInt(s[0].trim()));
            updateIdxStmt.addBatch();
        }
        updateIdxStmt.executeBatch();

        // reduce list by site
        LinkedHashMap<String, String> lhm = new LinkedHashMap<>();
        for (String[] s : maillist) {
            String line = "sender: " + s[1] + "    doctype: " + s[3] + "     reference: " + s[5] + "\n";
            lhm.merge(s[7], line, String::concat);
        }

        String[] creds = getSMTPCredentials();
        for (Map.Entry<String, String> sitekey : lhm.entrySet()) {
            String to = OVData.getSysMetaValue("system", "edimail", sitekey.getKey());
            if (to != null && !to.isBlank() && creds[1] != null && !creds[1].isBlank()) {
                sendEmail(to, "BlueSeer EDI transaction event(s) for entity: " + getSiteName(sitekey.getKey()), sitekey.getValue(), "", false);
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}
    
    public static void sendFTPErrorMail(String clientid, ArrayList<String[]> messages) {
    if (!"1".equals(getSysMetaValue("system", "ftp", "sendEmailOnError")) || messages == null) {
        return;
    }

    for (String[] s : messages) {
        if ("error".equals(s[0])) {
            String[] creds = getSMTPCredentials();
            String to = OVData.getSysMetaValue("system", "ftp", "errorEmailRecipient");
            if (to != null && !to.isBlank() && creds != null && creds[1] != null && !creds[1].isBlank()) {
                String body = "ClientID: \t" + clientid + "\n" +
                              "ErrorMessg: \t" + s[1] + "\n";
                sendEmail(to, "BlueSeer FTP Error ", body, "", false);
            }
            break;
        }
    }
}

public static void sendEDITranslationErrorMail(String[] c, ArrayList<String[]> messages) {
    if (!"1".equals(getSysMetaValue("system", "edi", "sendEmailOnError")) || messages == null) {
        return;
    }

    for (String[] s : messages) {
        if ("error".equals(s[0])) {
            sendEDITranslationErrorMail(c, s[1]);
            break;
        }
    }
}

public static void sendEDITranslationErrorMail(String[] c, String errormessage) {
    if (!"1".equals(getSysMetaValue("system", "edi", "sendEmailOnError"))) {
        return;
    }

    String[] creds = getSMTPCredentials();
    String to = OVData.getSysMetaValue("system", "edi", "errorEmailRecipient");
    if (to != null && !to.isBlank() && creds != null && creds[1] != null && !creds[1].isBlank()) {
        String body = buildEDIErrorBody(c, errormessage);
        sendEmail(to, "BlueSeer EDI translation Error ", body, "", false);
    }
}

public static void sendAS2ErrorMail(String[] c, ArrayList<String[]> messages) {
    if (!"1".equals(getSysMetaValue("system", "as2", "sendEmailOnError")) || messages == null) {
        return;
    }

    for (String[] s : messages) {
        if ("error".equals(s[0])) {
            String[] creds = getSMTPCredentials();
            String to = OVData.getSysMetaValue("system", "as2", "errorEmailRecipient");
            if (to != null && !to.isBlank() && creds != null && creds[1] != null && !creds[1].isBlank()) {
                String body = buildEDIErrorBody(c, s[1]);
                sendEmail(to, "BlueSeer EDI translation Error ", body, "", false);
            }
            break;
        }
    }
}

private static String buildEDIErrorBody(String[] c, String errormessage) {
    return "Sender: \t" + c[0] + "\n" +
           "Receiver: \t" + c[21] + "\n" +
           "DocType: \t" + c[1] + "\n" +
           "Map: \t" + c[2] + "\n" +
           "Date: \t" + new Date() + "\n" +
           "File: \t" + c[3] + "\n" +
           "ISA#: \t" + c[4] + "\n" +
           "GS#: \t" + c[5] + "\n" +
           "File: \t" + c[6] + "\n" +
           "ErrorMessg: \t" + errormessage + "\n";
}

    
    public static ArrayList<String> getEDIAckFile(String key, String batchdir, String segdelim) throws MalformedURLException, SmbException, UnknownHostException, IOException {
        
        if (bsmf.MainFrame.remoteDB && ! bsmf.MainFrame.isSSHConnected) {
            ArrayList<String[]> list = new ArrayList<>();
            list.add(new String[]{"id", "getEDIAckFile"});
            list.add(new String[]{"param1", key});
            list.add(new String[]{"param2", batchdir});
            list.add(new String[]{"param3", segdelim});
            try {
                return jsonToArrayListString(sendServerPost(list, "", null, "dataServEDI"));
            } catch (IOException ex) {
                bslog(ex);
                return null;
            }
        }
        
        String[] p = getEDI_IDXinfo(key, "edx_id");
        ArrayList<String> segments = EDData.readEDIRawFile(p[5],  
                                 cleanDirString(batchdir),
                                 true,
                                 "0",
                                 "0", 
                                 segdelim
                                 ); 
        return segments; 
    }
    
    public static ArrayList<String> getEDIRawFileByFile(String file, String key, String tablefield, String dir) throws MalformedURLException, SmbException, UnknownHostException, IOException {
        
        if (bsmf.MainFrame.remoteDB && ! bsmf.MainFrame.isSSHConnected) {
            ArrayList<String[]> list = new ArrayList<>();
            list.add(new String[]{"id", "getEDIRawFileByFile"});
            list.add(new String[]{"param1", file});
            list.add(new String[]{"param2", key});
            list.add(new String[]{"param3", tablefield});
            list.add(new String[]{"param4", dir});
            
            try {
                return jsonToArrayListString(sendServerPost(list, "", null, "dataServEDI"));
            } catch (IOException ex) {
                bslog(ex);
                return null;
            }
        }
        
        String[] p = getEDI_IDXinfo(key, tablefield);
        ArrayList<String> segments = EDData.readEDIRawFile(file,  
                                 cleanDirString(dir),
                                 true,
                                 "0",
                                 "0", 
                                 p[4]
                                 ); 
        return segments; 
    }
    
    
    public static int writeAS2Log(String[] c) {
    int returnkey = 0;
    String insertSql = "INSERT INTO as2_log (as2l_parent, as2l_id, as2l_dir, as2l_status, as2l_messg, as2l_datetime, as2l_mdn, as2l_site) " +
                       "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = dbtype.equals("sqlite")
                 ? con.prepareStatement(insertSql)
                 : con.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {

        ps.setInt(1, (c[0] == null || c[0].isBlank()) ? 0 : Integer.parseInt(c[0].trim()));
        ps.setString(2, c[1]);
        ps.setString(3, c[2]);
        ps.setString(4, c[3]);
        ps.setString(5, c[4]);
        ps.setString(6, c[5]);
        ps.setString(7, c[6]);
        ps.setString(8, c[7]);
        ps.executeUpdate();

        try (ResultSet rs = ps.getGeneratedKeys()) {
            while (rs.next()) {
                returnkey = rs.getInt(1);
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return returnkey;
}

    public static int writeAS2LogStop(String[] c) {
    // this method writes both the parent and detail records within as2_log
    // for scenarios where the AS2 listening server has insufficient info and bails
    // Detail is an unfortunate reproduction of Parent
    int returnkey = 0;
    String insertParentSql = "INSERT INTO as2_log (as2l_parent, as2l_id, as2l_dir, as2l_status, as2l_messg, as2l_datetime, as2l_mdn, as2l_site) " +
                             "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
    String insertDetailSql = "INSERT INTO as2_log (as2l_parent, as2l_status, as2l_messg) VALUES (?, ?, ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement parentStmt = dbtype.equals("sqlite")
                 ? con.prepareStatement(insertParentSql)
                 : con.prepareStatement(insertParentSql, Statement.RETURN_GENERATED_KEYS);
         PreparedStatement detailStmt = con.prepareStatement(insertDetailSql)) {

        parentStmt.setInt(1, (c[0] == null || c[0].isBlank()) ? 0 : Integer.parseInt(c[0].trim()));
        parentStmt.setString(2, c[1]);
        parentStmt.setString(3, c[2]);
        parentStmt.setString(4, c[3]);
        parentStmt.setString(5, c[4]);
        parentStmt.setString(6, c[5]);
        parentStmt.setString(7, c[6]);
        parentStmt.setString(8, c[7]);
        parentStmt.executeUpdate();

        try (ResultSet rs = parentStmt.getGeneratedKeys()) {
            while (rs.next()) {
                returnkey = rs.getInt(1);
            }
        }

        // now detail reproduction with as2l_logid of above parent return key
        // browse report needs this parent/detail structure...sadly
        detailStmt.setInt(1, returnkey);
        detailStmt.setString(2, c[3]);
        detailStmt.setString(3, c[4]);
        detailStmt.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    if ("error".equals(c[3]) && "1".equals(getSysMetaValue("system", "as2", "sendEmailOnError"))) {
        String to = OVData.getSysMetaValue("system", "as2", "errorEmailRecipient");
        if (to != null && !to.isBlank()) {
            String[] creds = getSMTPCredentials();
            if (creds != null && creds[1] != null && !creds[1].isBlank()) {
                sendEmail(to, "BlueSeer AS2 Server Error: " + c[1], c[4], "", false);
            }
        }
    }

    return returnkey;
}

    public static int writeAS2LogDetail(ArrayList<String[]> x, String as2id) {
    int returnkey = 0;
    boolean isError = false;
    String errorMessage = "";

    String insertDetailSql = "INSERT INTO as2_log (as2l_parent, as2l_status, as2l_messg) VALUES (?, ?, ?)";
    String updateParentSql = "UPDATE as2_log SET as2l_status = ? WHERE as2l_logid = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement insertStmt = con.prepareStatement(insertDetailSql);
         PreparedStatement updateStmt = con.prepareStatement(updateParentSql)) {

        for (String[] c : x) {
            String messg = (c[2] != null && c[2].length() >= 200) ? c[2].substring(0, 200) : c[2];
            insertStmt.setInt(1, (c[0] == null || c[0].isBlank()) ? 0 : Integer.parseInt(c[0].trim()));
            insertStmt.setString(2, c[1]);
            insertStmt.setString(3, messg);
            insertStmt.addBatch();
        }
        insertStmt.executeBatch();

        // now update parent status
        // if last entry = 'error'...then parent status = error...otherwise 'success'
        // if last entry = 'passive'...then set parent to 'passive' mod date: 20220906 TEV
        if (!x.isEmpty()) {
            String lastStatus = x.get(x.size() - 1)[1];
            String parentStatus;
            if ("error".equals(lastStatus)) {
                isError = true;
                errorMessage = x.get(0)[2];
                parentStatus = "error";
            } else if ("passive".equals(lastStatus)) {
                parentStatus = "passive";
            } else {
                parentStatus = "success";
            }

            int parentLogId = (x.get(0)[0] == null || x.get(0)[0].isBlank()) ? 0 : Integer.parseInt(x.get(0)[0].trim());
            updateStmt.setString(1, parentStatus);
            updateStmt.setInt(2, parentLogId);
            updateStmt.executeUpdate();
        }

    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    if (isError && "1".equals(getSysMetaValue("system", "as2", "sendEmailOnError"))) {
        String to = OVData.getSysMetaValue("system", "as2", "errorEmailRecipient");
        if (to != null && !to.isBlank()) {
            String[] creds = getSMTPCredentials();
            if (creds != null && creds[1] != null && !creds[1].isBlank()) {
                sendEmail(to, "BlueSeer AS2 Server Error: " + as2id, errorMessage, "", false);
            }
        }
    }

    return returnkey;
}

    
    public static void updateAS2LogStatus(String key, String status) {
    String updateSql = "UPDATE as2_log SET as2l_status = ? WHERE as2l_logid = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement updateStmt = con.prepareStatement(updateSql)) {

        int logId = (key == null || key.isBlank()) ? 0 : Integer.parseInt(key.trim());
        updateStmt.setString(1, status);
        updateStmt.setInt(2, logId);
        updateStmt.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

public static void updateAS2LogMDNFile(String key, String mdn) {
    String updateSql = "UPDATE as2_log SET as2l_mdn = ? WHERE as2l_logid = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement updateStmt = con.prepareStatement(updateSql)) {

        int logId = (key == null || key.isBlank()) ? 0 : Integer.parseInt(key.trim());
        updateStmt.setString(1, mdn);
        updateStmt.setInt(2, logId);
        updateStmt.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

    public static int writeEDIIDX(String[] c) {
    int returnkey = 0;
    String sqlInsert = "INSERT INTO edi_idx (" +
            "edx_comkey, edx_sender, edx_receiver, " +
            "edx_infiletype, edx_indoctype, edx_inbatch, " +
            "edx_outfiletype, edx_outdoctype, edx_outbatch, " +
            "edx_ctrlnum, edx_gsctrlnum, edx_stctrlnum, " +
            "edx_isastart, edx_isaend, edx_docstart, edx_docend, " +
            "edx_outisastart, edx_outisaend, edx_outdocstart, edx_outdocend, " +
            "edx_ref, " +
            "edx_indir, edx_infile, edx_outdir, edx_outfile, " +
            "edx_ackfile, edx_ack, " +
            "edx_segdelim, edx_elmdelim, edx_subdelim, " +
            "edx_outsegdelim, edx_outelmdelim, edx_outsubdelim, " +
            "edx_status, edx_site" +
            ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = "sqlite".equals(dbtype)
                 ? con.prepareStatement(sqlInsert)
                 : con.prepareStatement(sqlInsert, Statement.RETURN_GENERATED_KEYS)) {

        ps.setInt(1, parseIntOrDefault(c[22]));
        ps.setString(2, c[0]);   // sender
        ps.setString(3, c[21]);  // receiver
        ps.setString(4, c[28]);  // infiletype
        ps.setString(5, c[1]);   // indoctype
        ps.setString(6, c[24]);  // inbatch
        ps.setString(7, c[29]);  // outfiletype
        ps.setString(8, c[15]);  // outdoctype
        ps.setString(9, c[25]);  // outbatch
        ps.setString(10, c[4]);  // isactrlnum
        ps.setString(11, c[5]);  // gsctrlnum
        ps.setString(12, c[6]);  // stctrlnum
        ps.setInt(13, parseIntOrDefault(c[17])); // isastart
        ps.setInt(14, parseIntOrDefault(c[18])); // isaend
        ps.setInt(15, parseIntOrDefault(c[19])); // docstart
        ps.setInt(16, parseIntOrDefault(c[20])); // docend
        ps.setInt(17, parseIntOrDefault(c[31])); // outisastart
        ps.setInt(18, parseIntOrDefault(c[32])); // outisaend
        ps.setInt(19, parseIntOrDefault(c[33])); // outdocstart
        ps.setInt(20, parseIntOrDefault(c[34])); // outdocend
        ps.setString(21, c[7]);  // ref
        ps.setString(22, c[26]); // indir
        ps.setString(23, c[3]);  // infile
        ps.setString(24, c[27]); // outdir
        ps.setString(25, c[8]);  // outfile
        ps.setString(26, "");    // ack file
        ps.setInt(27, 0);        // ack yes or no 1 or 0
        ps.setInt(28, parseIntOrDefault(c[9]));
        ps.setInt(29, parseIntOrDefault(c[10]));
        ps.setInt(30, parseIntOrDefault(c[11]));
        ps.setInt(31, parseIntOrDefault(c[35]));
        ps.setInt(32, parseIntOrDefault(c[36]));
        ps.setInt(33, parseIntOrDefault(c[37]));
        ps.setString(34, "success"); // status
        ps.setString(35, c[39]);
        ps.executeUpdate();

        try (ResultSet rs = ps.getGeneratedKeys()) {
            while (rs.next()) {
                returnkey = rs.getInt(1);
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return returnkey;
}

private static int parseIntOrDefault(String val) {
    return (val == null || val.isBlank()) ? 0 : Integer.parseInt(val.trim());
}
   
    public static void updateEDIIDX(int key, String[] c) {
    String updateSql = "UPDATE edi_idx SET " +
            "edx_sender = ?, edx_receiver = ?, edx_infiletype = ?, edx_indoctype = ?, edx_inbatch = ?, " +
            "edx_outfiletype = ?, edx_outdoctype = ?, edx_outbatch = ?, edx_ctrlnum = ?, edx_gsctrlnum = ?, " +
            "edx_stctrlnum = ?, edx_isastart = ?, edx_isaend = ?, edx_docstart = ?, edx_docend = ?, " +
            "edx_outisastart = ?, edx_outisaend = ?, edx_outdocstart = ?, edx_outdocend = ?, edx_ref = ?, " +
            "edx_indir = ?, edx_infile = ?, edx_outdir = ?, edx_outfile = ?, edx_ackfile = ?, edx_ack = ?, " +
            "edx_segdelim = ?, edx_elmdelim = ?, edx_subdelim = ?, " +
            "edx_outsegdelim = ?, edx_outelmdelim = ?, edx_outsubdelim = ?, edx_status = ? " +
            "WHERE edx_id = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(updateSql)) {

        ps.setString(1, c[0]);
        ps.setString(2, c[21]);
        ps.setString(3, c[28]);
        ps.setString(4, c[1]);
        ps.setString(5, c[24]);
        ps.setString(6, c[29]);
        ps.setString(7, c[15]);
        ps.setString(8, c[25]);
        ps.setString(9, c[4]);
        ps.setString(10, c[5]);
        ps.setString(11, c[6]);
        ps.setInt(12, parseIntOrDefault(c[17])); // edx_isastart
        ps.setInt(13, parseIntOrDefault(c[18])); // edx_isaend
        ps.setInt(14, parseIntOrDefault(c[19])); // edx_docstart
        ps.setInt(15, parseIntOrDefault(c[20])); // edx_docend
        ps.setInt(16, parseIntOrDefault(c[31])); // edx_outisastart
        ps.setInt(17, parseIntOrDefault(c[32])); // edx_outisaend
        ps.setInt(18, parseIntOrDefault(c[33])); // edx_outdocstart
        ps.setInt(19, parseIntOrDefault(c[34])); // edx_outdocend
        ps.setString(20, c[7]);
        ps.setString(21, c[26]);
        ps.setString(22, c[3]);
        ps.setString(23, c[27]);
        ps.setString(24, c[8]);
        ps.setString(25, "");                    // edx_ackfile
        ps.setInt(26, 0);                        // edx_ack
        ps.setInt(27, parseIntOrDefault(c[9]));  // edx_segdelim
        ps.setInt(28, parseIntOrDefault(c[10])); // edx_elmdelim
        ps.setInt(29, parseIntOrDefault(c[11])); // edx_subdelim
        ps.setInt(30, parseIntOrDefault(c[35])); // edx_outsegdelim
        ps.setInt(31, parseIntOrDefault(c[36])); // edx_outelmdelim
        ps.setInt(32, parseIntOrDefault(c[37])); // edx_outsubdelim
        ps.setString(33, c[23]);                 // edx_status
        ps.setInt(34, key);                      // edx_id
        ps.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

public static void updateEDIIDXStatus(int key, String status) {
    String updateSql = "UPDATE edi_idx SET edx_status = ? WHERE edx_id = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(updateSql)) {

        ps.setString(1, status);
        ps.setInt(2, key);
        ps.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

public static void updateEDIIDXAcks(ArrayList<String[]> keys) {
    // keys is a string[] with doctype, groupctrlnum, docctrlnum, ackfile
    String updateSql = "UPDATE edi_idx SET edx_ackfile = ?, edx_ack = 1 " +
                       "WHERE edx_outdoctype = ? AND edx_gsctrlnum = ? AND edx_stctrlnum = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(updateSql)) {

        for (String[] key : keys) {
            ps.setString(1, key[3]);
            ps.setString(2, key[0]);
            ps.setString(3, key[1]);
            ps.setString(4, key[2]);
            ps.addBatch();
        }
        ps.executeBatch();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

public static int updateEDIIDXAcksAllGroup(String doctype, String groupid, String senderid, String ackfile) {
    // some 997s do not send ST specific...but GS (group specific)...update all doc of GS group ID
    int count = 0;
    String updateSql = "UPDATE edi_idx SET edx_ackfile = ?, edx_ack = 1 " +
                       "WHERE edx_outdoctype = ? AND edx_gsctrlnum = ? AND edx_receiver = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(updateSql)) {

        ps.setString(1, ackfile);
        ps.setString(2, doctype);
        ps.setString(3, groupid);
        ps.setString(4, senderid); // sender should be receiver of original outbound transmission
        count = ps.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return count;
}

public static int updateEDIIDXAcksAllGroupCONTRL(String doctype, String controlnbr, String senderid, String ackfile) {
    // some 997s do not send ST specific...but GS (group specific)...update all doc of GS group ID
    int count = 0;
    String updateSql = "UPDATE edi_idx SET edx_ackfile = ?, edx_ack = 1 " +
                       "WHERE edx_outdoctype = ? AND edx_ctrlnum = ? AND edx_receiver = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(updateSql)) {

        ps.setString(1, ackfile);
        ps.setString(2, doctype);
        ps.setString(3, controlnbr);
        ps.setString(4, senderid); // sender should be receiver of original outbound transmission
        count = ps.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return count;
}

    
    public static ArrayList parseFile(char[] cbuf, String filename)   {
    ArrayList<String> doc = new ArrayList<String>();
    
    if (cbuf == null || cbuf.length <= 3) {
        return doc;
    }
    
    char flddelim = 0;
    char subdelim = 0;
    char segdelim = 0;
    
    String flddelim_str = "";
    String subdelim_str = "";
    String segdelim_str = "";
    
    /* lets set the delimiters X12 */
    if (cbuf[0] == 'I' &&
        cbuf[1] == 'S' &&
        cbuf[2] == 'A') {
           flddelim = cbuf[103];
           subdelim = cbuf[104];
           segdelim = cbuf[105];
        flddelim_str = String.valueOf(flddelim);
        subdelim_str = String.valueOf(subdelim);
        segdelim_str = String.valueOf(segdelim);
        
          // special case for 0d0a ...if so use both characters as segment delimiter
           if (String.format("%02x",(int) cbuf[105]).equals("0d") && String.format("%02x",(int) cbuf[106]).equals("0a")) {
            segdelim_str = String.valueOf(cbuf[105]) + String.valueOf(cbuf[106]);  
           }
        
        
        
        if (flddelim_str.equals("*")) {
            flddelim_str = "\\*";
        }
        if (flddelim_str.equals("^")) {
            flddelim_str = "\\^";
        }
              
    } 
    
     /* lets set the delimiters EDIFACT */
    if (cbuf[0] == 'U' &&
        cbuf[1] == 'N' &&
        cbuf[2] == 'B') {
           flddelim = '+';
           subdelim = ':';
           segdelim = '\'';
        flddelim_str = String.valueOf(flddelim);
        subdelim_str = String.valueOf(subdelim);
        segdelim_str = String.valueOf(segdelim);
        
        if (flddelim_str.equals("*")) {
            flddelim_str = "\\*";
        }
        if (flddelim_str.equals("^")) {
            flddelim_str = "\\^";
        }
              
    } 
    
    /* lets set delimiters for CSV */
    if (filename.toUpperCase().endsWith(".CSV") ) {
           flddelim = ',';
           subdelim = ':';
           segdelim = '\n';
        flddelim_str = String.valueOf(flddelim);
        subdelim_str = String.valueOf(subdelim);
        segdelim_str = String.valueOf(segdelim);
    }
    
    /* lets set delimiters for XML */
    if (filename.toUpperCase().endsWith(".XML") ) {
           segdelim = '\n';
        segdelim_str = String.valueOf(segdelim);
    }
    
    
    
    StringBuilder segment = new StringBuilder();
    if (filename.toUpperCase().endsWith(".XML") ) {
        for (int i = 0; i < cbuf.length; i++) {
        segment.append(cbuf[i]);
        }
        doc.add(segment.toString());
    } else {
        
    for (int i = 0; i < cbuf.length; i++) {
        if (cbuf[i] == segdelim) {
            doc.add(segment.toString());
            segment.delete(0, segment.length());
        } else {
            if (! (String.format("%02x",(int) cbuf[i]).equals("0d") || String.format("%02x",(int) cbuf[i]).equals("0a")) ) {
                segment.append(cbuf[i]);
            } 
        }
    } 
    
    }
    
    return doc;
    }
   
    public static ArrayList parseCbuf(char[] cbuf, String[] delims)   {
    // delims should be in seg,ele,sub order
    ArrayList<String> doc = new ArrayList<String>();
    char segdelim = (char) delims[0].charAt(0);
    StringBuilder segment = new StringBuilder();
    
    for (int i = 0; i < cbuf.length; i++) {
        if (cbuf[i] == segdelim) {
            doc.add(segment.toString());
            segment.delete(0, segment.length());
        } else {
            if (! (String.format("%02x",(int) cbuf[i]).equals("0d") || String.format("%02x",(int) cbuf[i]).equals("0a")) ) {
                segment.append(cbuf[i]);
            } 
        }
    } 
    
   
    
    return doc;
    }
   
    public static ArrayList<String> cbufToList(char[] cbuf, String[] delims) {
        ArrayList<String> x = new ArrayList<String>();
        x = EDData.parseCbuf(cbuf, delims);
        return x;
    }
    
    
    public static String[] getDelimiters(char[] cbuf, String filename)   {
    // returns as string characters "*" ...not decimal
        
        String[] x = null;
    
    char flddelim = 0;
    char subdelim = 0;
    char segdelim = 0;
    
    
    /* lets set the delimiters X12 */
    if (cbuf[0] == 'I' &&
        cbuf[1] == 'S' &&
        cbuf[2] == 'A') {
           flddelim = cbuf[103];
           subdelim = cbuf[104];
           segdelim = cbuf[105];
           x = new String[]{String.valueOf(segdelim), String.valueOf(flddelim), String.valueOf(subdelim)};
        
        
          // special case for 0d0a ...if so use both characters as segment delimiter
           
           if (String.format("%02x",(int) cbuf[105]).equals("0d") && String.format("%02x",(int) cbuf[106]).equals("0a")) {
            x[0] = String.valueOf(cbuf[105]) + String.valueOf(cbuf[106]);  
           }
          
        
        
        /*
        if (x[0].equals("*")) {
            x[0] = "\\*";
        }
        if (x[0].equals("^")) {
            x[0] = "\\^";
        }
        */
        return x;
    } 
    
    StringBuilder sb = new StringBuilder();
    sb.append(cbuf, 0, 3);
    String una_unb = new String(cbuf,9,3); // file may be prefixed with UNA service tag...EX: UNAxxxxx'UNB
    if (sb.toString().equals("UNB") || ( sb.toString().equals("UNA") && una_unb.equals("UNB")) ) {
         
         // 39 = '
         // 58 = :
         // 43 = +
         // 63 = ?
         // char segdelim = (char) Integer.valueOf("39").intValue(); 
         if (sb.toString().equals("UNA")) {
             segdelim = cbuf[8];
             flddelim = cbuf[4];
             subdelim = cbuf[3];
         } else {
           flddelim = '+';
           subdelim = ':';
           segdelim = '\'';
         }
    
           
           
        x = new String[]{String.valueOf(segdelim), String.valueOf(flddelim), String.valueOf(subdelim)};
           
        x[0] = escapeDelimiter(x[0]);
        x[1] = escapeDelimiter(x[1]);
        x[2] = escapeDelimiter(x[2]);
       
        return x;     
    } 
    
    /* lets set delimiters for CSV */
    if (filename.toUpperCase().endsWith(".CSV") ) {
           flddelim = ',';
           subdelim = ':';
           segdelim = '\n';
        x = new String[]{String.valueOf(segdelim), String.valueOf(flddelim), String.valueOf(subdelim)};
        
        return x;
    }
    
    /* lets set delimiters for XML */
    if (filename.toUpperCase().endsWith(".XML") ) {
           segdelim = '\n';
        x = new String[]{String.valueOf(segdelim),"",""};
        return x;
    }
    
    if (x == null) {
           segdelim = '\n';
        x = new String[]{String.valueOf(segdelim),"",""};
    }
    
    return x;
    }
       
     
    public static boolean CreateShipperHdrEDI(String[] control, String nbr, String bol, String billto, String shipto,
                                          String so, String po, String shipdate, String orddate, String remarks, String shipvia) {
    boolean isError = false;
    String selectCmSql = "SELECT cm_ar_acct, cm_ar_cc, cm_carrier, cm_terms, cm_tax_code, cm_onhold, cm_curr " +
                         "FROM cm_mstr WHERE cm_code = ?";
    String insertShipSql = "INSERT INTO ship_mstr (" +
                           "sh_id, sh_cust, sh_ship, sh_shipdate, sh_po_date, sh_bol, sh_po, sh_rmks, " +
                           "sh_userid, sh_site, sh_curr, sh_cust_terms, sh_taxcode, sh_ar_acct, sh_ar_cc" +
                           ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectCmStmt = con.prepareStatement(selectCmSql)) {

        boolean proceed = true;
        int i = 0;
        DateFormat dfdate = new SimpleDateFormat("yyyy-MM-dd");
        java.util.Date now = new java.util.Date();

        // initialize ord and due date if blank
        if (orddate == null || orddate.isEmpty()) {
            orddate = dfdate.format(now);
        }
        if (shipdate == null || shipdate.isEmpty()) {
            shipdate = dfdate.format(now);
        }

        if (!BlueSeerUtils.isValidDateStr(orddate)) {
            if (orddate.length() == 8) {
                DateFormat format = new SimpleDateFormat("yyyyMMdd");
                Date mydate = format.parse(orddate);
                orddate = BlueSeerUtils.setDateFormat(mydate);
            } else if (orddate.length() == 6) {
                DateFormat format = new SimpleDateFormat("yyMMdd");
                Date mydate = format.parse(orddate);
                orddate = BlueSeerUtils.setDateFormat(mydate);
            }
        }

        if (!BlueSeerUtils.isValidDateStr(shipdate)) {
            if (shipdate.length() == 8) {
                DateFormat format = new SimpleDateFormat("yyyyMMdd");
                Date mydate = format.parse(shipdate);
                shipdate = BlueSeerUtils.setDateFormat(mydate);
            } else if (shipdate.length() == 6) {
                DateFormat format = new SimpleDateFormat("yyMMdd");
                Date mydate = format.parse(shipdate);
                shipdate = BlueSeerUtils.setDateFormat(mydate);
            }
        }

        // get billto specific data
        String acct = "";
        String cc = "";
        String terms = "";
        String carrier = "";
        String onhold = "";
        String curr = "";
        String taxcode = "";
        String site = OVData.getDefaultSite();

        selectCmStmt.setString(1, billto);
        try (ResultSet res = selectCmStmt.executeQuery()) {
            while (res.next()) {
                i++;
                acct = res.getString("cm_ar_acct");
                cc = res.getString("cm_ar_cc");
                carrier = res.getString("cm_carrier");
                terms = res.getString("cm_terms");
                taxcode = res.getString("cm_tax_code");
                onhold = res.getString("cm_onhold");
                curr = res.getString("cm_curr");
            }
        }

        if (i == 0) {
            proceed = false;
            writeEDILog(control, "ERROR", " Unknown Billto=" + billto);
        }
        if (acct == null || acct.isEmpty() || cc == null || cc.isEmpty() || terms == null || terms.isEmpty()) {
            proceed = false;
            writeEDILog(control, "ERROR", "cust " + billto + " Acct or CC or Terms is empty");
        }

        if (shipvia != null && !shipvia.isEmpty()) {
            carrier = shipvia;
        }

        if (proceed) {
            try (PreparedStatement insertShipStmt = con.prepareStatement(insertShipSql)) {
                insertShipStmt.setString(1, nbr);
                insertShipStmt.setString(2, billto);
                insertShipStmt.setString(3, shipto);
                insertShipStmt.setString(4, shipdate);
                insertShipStmt.setString(5, orddate);
                insertShipStmt.setString(6, bol);
                insertShipStmt.setString(7, po);
                insertShipStmt.setString(8, remarks);
                insertShipStmt.setString(9, bsmf.MainFrame.userid);
                insertShipStmt.setString(10, site);
                insertShipStmt.setString(11, curr);
                insertShipStmt.setString(12, terms);
                insertShipStmt.setString(13, taxcode);
                insertShipStmt.setString(14, acct);
                insertShipStmt.setString(15, cc);
                insertShipStmt.executeUpdate();
            }
        } else {
            isError = true;
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
        isError = true;
    }

    return isError;
}

     
       public static void CreateFOTDETFrom990i(String[] control, String nbr, String scac, String yesno, String reasoncode) {
    String insertFotSql = "INSERT INTO fot_det (fot_nbr, fot_uniqueid, fot_partnerid, fot_doctype, fot_docfile, fot_status, fot_remarks, fot_date) " +
                          "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
    String updateFoSql = "UPDATE fo_mstr SET fo_status = ? WHERE fo_nbr = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement insertFotStmt = con.prepareStatement(insertFotSql);
         PreparedStatement updateFoStmt = con.prepareStatement(updateFoSql)) {

        DateFormat dfdate = new SimpleDateFormat("yyyy-MM-dd");
        String today = dfdate.format(new java.util.Date());

        insertFotStmt.setString(1, nbr);
        insertFotStmt.setString(2, control[4] + "-" + control[6]);
        insertFotStmt.setString(3, control[0]);
        insertFotStmt.setString(4, control[1]);
        insertFotStmt.setString(5, control[3]);
        insertFotStmt.setString(6, yesno);
        insertFotStmt.setString(7, reasoncode);
        insertFotStmt.setString(8, today);
        insertFotStmt.executeUpdate();

        // now lets attempt to update the fo_mstr with response.
        String status = "";
        if ("E".equals(yesno) || "D".equals(yesno)) {
            status = "Declined";
        } else if ("A".equals(yesno)) {
            status = "Accepted";
        }

        updateFoStmt.setString(1, status);
        updateFoStmt.setString(2, nbr);
        updateFoStmt.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

public static void CreateFOTDETFrom204i(String[] control, String nbr, String remarks, String custfo) {
    String insertFotSql = "INSERT INTO fot_det (fot_nbr, fot_uniqueid, fot_partnerid, fot_doctype, fot_docfile, fot_dir, fot_remarks, fot_date) " +
                          "VALUES (?, ?, ?, ?, ?, 'In', ?, ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement insertFotStmt = con.prepareStatement(insertFotSql)) {

        DateFormat dfdate = new SimpleDateFormat("yyyy-MM-dd");
        String today = dfdate.format(new java.util.Date());

        insertFotStmt.setString(1, nbr);
        insertFotStmt.setString(2, custfo);
        insertFotStmt.setString(3, control[0]);
        insertFotStmt.setString(4, control[1]);
        insertFotStmt.setString(5, control[3]);
        insertFotStmt.setString(6, remarks);
        insertFotStmt.setString(7, today);
        insertFotStmt.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

public static void CreateFOTDETFrom220i(String[] control, String nbr, String scac, String yesno, String remarks, String amount) {
    String insertFotSql = "INSERT INTO fot_det (fot_nbr, fot_uniqueid, fot_partnerid, fot_doctype, fot_docfile, fot_status, fot_remarks, fot_amt, fot_date) " +
                          "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement insertFotStmt = con.prepareStatement(insertFotSql)) {

        DateFormat dfdate = new SimpleDateFormat("yyyy-MM-dd");
        String today = dfdate.format(new java.util.Date());

        String status = "";
        if ("44".equals(yesno)) {
            status = "Rejected";
        } else if ("11".equals(yesno)) {
            status = "Accepted";
        }

        insertFotStmt.setString(1, nbr);
        insertFotStmt.setString(2, control[4] + "-" + control[6]);
        insertFotStmt.setString(3, control[0]);
        insertFotStmt.setString(4, control[1]);
        insertFotStmt.setString(5, control[3]);
        insertFotStmt.setString(6, status);
        insertFotStmt.setString(7, remarks);
        insertFotStmt.setDouble(8, (amount == null || amount.isBlank()) ? 0.0 : Double.parseDouble(amount.trim()));
        insertFotStmt.setString(9, today);
        insertFotStmt.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

       
       
      public static String CreateFOMSTRFrom204i(String[] control, String custfo, String carrier, String equiptype,
                                          String remarks, String bol, String cust, String tpid, String weight, String ref) {
    String fo = "";
    String selectFoSql = "SELECT 1 FROM fo_mstr WHERE fo_custfo = ? AND fo_dir = 'In'";
    String insertFoSql = "INSERT INTO fo_mstr (" +
                         "fo_nbr, fo_dir, fo_type, fo_tpid, fo_cust, fo_custfo, fo_carrier, fo_carrier_assigned, " +
                         "fo_equipment_type, fo_rmks, fo_status, fo_bol, fo_date, fo_weight, fo_ref" +
                         ") VALUES (?, 'In', 'tender', ?, ?, ?, ?, ?, ?, ?, 'Open', ?, ?, ?, ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectFoStmt = con.prepareStatement(selectFoSql)) {

        selectFoStmt.setString(1, custfo);

        boolean exists;
        try (ResultSet res = selectFoStmt.executeQuery()) {
            exists = res.next();
        }

        if (!exists) {
            DateFormat dfdate = new SimpleDateFormat("yyyy-MM-dd");
            String today = dfdate.format(new java.util.Date());
            fo = String.valueOf(OVData.getNextNbr("fo"));

            try (PreparedStatement insertFoStmt = con.prepareStatement(insertFoSql)) {
                insertFoStmt.setString(1, fo);
                insertFoStmt.setString(2, tpid);
                insertFoStmt.setString(3, cust);
                insertFoStmt.setString(4, custfo);
                insertFoStmt.setString(5, carrier);
                insertFoStmt.setString(6, carrier);
                insertFoStmt.setString(7, equiptype);
                insertFoStmt.setString(8, remarks);
                insertFoStmt.setString(9, bol);
                insertFoStmt.setString(10, today);
                insertFoStmt.setDouble(11, (weight == null || weight.isBlank()) ? 0.0 : Double.parseDouble(weight.trim()));
                insertFoStmt.setString(12, ref);
                insertFoStmt.executeUpdate();
            }

            // create the fot_det
            CreateFOTDETFrom204i(control, fo, remarks, custfo);
            EDData.writeEDILog(control, "INFO", "FONbr: " + custfo);
        } else {
            EDData.writeEDILog(control, "INFO", "duplicate: " + custfo);
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return fo;
}

public static String CancelFOFrom204i(String custfo) {
    String fo = "";
    String selectFoSql = "SELECT fo_status FROM fo_mstr WHERE fo_custfo = ? AND fo_dir = 'In'";
    String updateFoSql = "UPDATE fo_mstr SET fo_status = 'Cancelled' WHERE fo_custfo = ?";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectFoStmt = con.prepareStatement(selectFoSql)) {

        String status = "";
        selectFoStmt.setString(1, custfo);

        try (ResultSet res = selectFoStmt.executeQuery()) {
            while (res.next()) {
                status = res.getString("fo_status");
            }
        }

        if (!"InTransit".equals(status)) {
            try (PreparedStatement updateFoStmt = con.prepareStatement(updateFoSql)) {
                updateFoStmt.setString(1, custfo);
                updateFoStmt.executeUpdate();
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return fo;
}

         
      
    public static void CreateFODDETFrom204i(String fo, String line, String type, String shipper, String delvdate, String delvtime,
                                        String shipdate, String shiptime, String addrcode, String addrname, String addrline1,
                                        String addrline2, String addrcity, String addrstate, String addrzip, String units,
                                        String boxes, String weight, String weightuom, String ref, String remarks) {
    String insertSql = "INSERT INTO fod_det (" +
                       "fod_nbr, fod_line, fod_type, fod_shipper, fod_delvdate, fod_delvtime, fod_shipdate, fod_shiptime, " +
                       "fod_code, fod_name, fod_addr1, fod_addr2, fod_city, fod_state, fod_zip, " +
                       "fod_units, fod_boxes, fod_weight, fod_wt_uom, fod_ref, fod_remarks" +
                       ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(insertSql)) {

        int unitsVal = (units == null || units.isBlank()) ? 0 : Integer.parseInt(units.trim());
        double weightVal = (weight == null || weight.isBlank()) ? 0.0 : Double.parseDouble(weight.trim());

        ps.setString(1, fo);
        ps.setString(2, line);
        ps.setString(3, type);
        ps.setString(4, shipper);
        ps.setString(5, delvdate);
        ps.setString(6, delvtime);
        ps.setString(7, shipdate);
        ps.setString(8, shiptime);
        ps.setString(9, addrcode);
        ps.setString(10, addrname);
        ps.setString(11, addrline1);
        ps.setString(12, addrline2);
        ps.setString(13, addrcity);
        ps.setString(14, addrstate);
        ps.setString(15, addrzip);
        ps.setInt(16, unitsVal);
        ps.setString(17, boxes);
        ps.setDouble(18, weightVal);
        ps.setString(19, weightuom);
        ps.setString(20, ref);
        ps.setString(21, remarks);
        ps.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

public static void CreateFOTDETFrom214i(String[] control, String nbr, String scac, String pronbr, String status,
                                        String remarks, String lat, String lon, String equipmentnbr, String equipmenttype,
                                        String apptdate, String appttime) {
    String insertSql = "INSERT INTO fot_det (" +
                       "fot_nbr, fot_uniqueid, fot_partnerid, fot_doctype, fot_docfile, fot_status, fot_remarks, " +
                       "fot_lat, fot_lon, fot_equipnbr, fot_equiptype, fot_apptdate, fot_appttime, fot_date, fot_dir" +
                       ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'In')";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(insertSql)) {

        DateFormat dfdate = new SimpleDateFormat("yyyy-MM-dd");
        String today = dfdate.format(new java.util.Date());

        String s = "";
        if ("AF".equals(status)) {
            s = "Pickup";
        } else if ("X6".equals(status)) {
            s = "Transit";
        } else if ("X1".equals(status)) {
            s = "Delivery";
        } else if ("SD".equals(status)) {
            s = "Delay";
        }

        ps.setString(1, nbr);
        ps.setString(2, control[4] + "-" + pronbr);
        ps.setString(3, control[0]);
        ps.setString(4, control[1]);
        ps.setString(5, control[3]);
        ps.setString(6, s);
        ps.setString(7, remarks);
        ps.setString(8, lat);
        ps.setString(9, lon);
        ps.setString(10, equipmentnbr);
        ps.setString(11, equipmenttype);
        ps.setString(12, apptdate);
        ps.setString(13, appttime);
        ps.setString(14, today);
        ps.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

public static void CreateFreightEDIRecs(String[] c, String nbr) {
    String insertSql = "INSERT INTO fot_det (fot_nbr, fot_uniqueid, fot_partnerid, fot_doctype, fot_docfile, fot_date) " +
                       "VALUES (?, ?, ?, ?, ?, ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(insertSql)) {

        DateFormat dfdate = new SimpleDateFormat("yyyy-MM-dd");
        String today = dfdate.format(new java.util.Date());

        ps.setString(1, nbr);
        ps.setString(2, c[4]);
        ps.setString(3, c[0]);
        ps.setString(4, c[1]);
        ps.setString(5, c[3]);
        ps.setString(6, today);
        ps.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}
  
      
      public static boolean CreateSalesOrderHdr(String[] control, String nbr, String billto, String shipto, String po,
                                        String duedate, String orddate, String remarks, String shipvia) {
    boolean isError = false;
    String selectCmSql = "SELECT cm_ar_acct, cm_ar_cc, cm_carrier, cm_terms, cm_onhold " +
                         "FROM cm_mstr WHERE cm_code = ?";
    String insertSoSql = "INSERT INTO so_mstr (" +
                         "so_nbr, so_cust, so_ship, so_po, so_ord_date, so_due_date, " +
                         "so_create_date, so_userid, so_status, so_rmks, so_terms, " +
                         "so_ar_acct, so_ar_cc, so_shipvia, so_type, so_site, so_onhold" +
                         ") VALUES (?, ?, ?, ?, ?, ?, ?, 'edi', 'open', ?, ?, ?, ?, ?, 'DISCRETE', ?, ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectCmStmt = con.prepareStatement(selectCmSql)) {

        boolean proceed = true;
        int i = 0;
        DateFormat dfdate = new SimpleDateFormat("yyyy-MM-dd");
        java.util.Date now = new java.util.Date();

        // initialize ord and due date if blank
        if (orddate == null || orddate.isEmpty()) {
            orddate = dfdate.format(now);
        }
        if (duedate == null || duedate.isEmpty()) {
            duedate = dfdate.format(now);
        }

        if (!BlueSeerUtils.isValidDateStr(orddate)) {
            if (orddate.length() == 8) {
                DateFormat format = new SimpleDateFormat("yyyyMMdd");
                Date mydate = format.parse(orddate);
                orddate = BlueSeerUtils.setDateFormat(mydate);
            } else if (orddate.length() == 6) {
                DateFormat format = new SimpleDateFormat("yyMMdd");
                Date mydate = format.parse(orddate);
                orddate = BlueSeerUtils.setDateFormat(mydate);
            }
        }

        if (!BlueSeerUtils.isValidDateStr(duedate)) {
            if (duedate.length() == 8) {
                DateFormat format = new SimpleDateFormat("yyyyMMdd");
                Date mydate = format.parse(duedate);
                duedate = BlueSeerUtils.setDateFormat(mydate);
            } else if (duedate.length() == 6) {
                DateFormat format = new SimpleDateFormat("yyMMdd");
                Date mydate = format.parse(duedate);
                duedate = BlueSeerUtils.setDateFormat(mydate);
            }
        }

        // get billto specific data
        String acct = "";
        String cc = "";
        String terms = "";
        String carrier = "";
        String onhold = "";
        String site = OVData.getDefaultSite();

        selectCmStmt.setString(1, billto);
        try (ResultSet res = selectCmStmt.executeQuery()) {
            while (res.next()) {
                i++;
                acct = res.getString("cm_ar_acct");
                cc = res.getString("cm_ar_cc");
                carrier = res.getString("cm_carrier");
                terms = res.getString("cm_terms");
                onhold = res.getString("cm_onhold");
            }
        }

        if (i == 0) {
            proceed = false;
            writeEDILog(control, "ERROR", " Unknown Billto=" + billto);
        }
        if (acct == null || acct.isEmpty() || cc == null || cc.isEmpty() || terms == null || terms.isEmpty()) {
            proceed = false;
            writeEDILog(control, "ERROR", "cust " + billto + " Acct or CC or Terms is empty");
        }

        if (shipvia != null && !shipvia.isEmpty()) {
            carrier = shipvia;
        }

        if (proceed) {
            try (PreparedStatement insertSoStmt = con.prepareStatement(insertSoSql)) {
                insertSoStmt.setString(1, nbr);
                insertSoStmt.setString(2, billto);
                insertSoStmt.setString(3, shipto);
                insertSoStmt.setString(4, po);
                insertSoStmt.setString(5, orddate);
                insertSoStmt.setString(6, duedate);
                insertSoStmt.setString(7, dfdate.format(now));
                insertSoStmt.setString(8, remarks);
                insertSoStmt.setString(9, terms);
                insertSoStmt.setString(10, acct);
                insertSoStmt.setString(11, cc);
                insertSoStmt.setString(12, carrier);
                insertSoStmt.setString(13, site);
                insertSoStmt.setString(14, onhold);
                insertSoStmt.executeUpdate();
            }
        } else {
            isError = true;
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
        isError = true;
    }

    return isError;
}

      public static void CreateSalesOrderDet(String nbr, String billto, String part, String custpart, String skupart,
                                       String po, String qty, String listprice, String discpercent, String netprice,
                                       String duedate, String ref, String line) {
    String insertSql = "INSERT INTO sod_det (" +
                       "sod_nbr, sod_item, sod_site, sod_po, sod_ord_qty, sod_netprice, sod_listprice, sod_disc, " +
                       "sod_due_date, sod_shipped_qty, sod_custitem, sod_status, sod_line" +
                       ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?, 'open', ?)";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement ps = con.prepareStatement(insertSql)) {

        String site = OVData.getDefaultSite();

        ps.setString(1, nbr);
        ps.setString(2, part);
        ps.setString(3, site);
        ps.setString(4, po);
        ps.setDouble(5, parseDoubleOrDefault(qty));
        ps.setDouble(6, parseDoubleOrDefault(netprice));
        ps.setDouble(7, parseDoubleOrDefault(listprice));
        ps.setDouble(8, parseDoubleOrDefault(discpercent));
        ps.setString(9, duedate);
        ps.setString(10, custpart);
        ps.setInt(11, parseIntOrDefault(line));
        ps.executeUpdate();

    } catch (Exception e) {
        MainFrame.bslog(e);
    }
}

private static double parseDoubleOrDefault(String val) {
    return (val == null || val.isBlank()) ? 0.0 : Double.parseDouble(val.trim());
}
 
     public static String GetBlanketOrderLine(String[] control, String shipto, String part, String po) {
    String myreturn = "";
    String selectSoSql = "SELECT so_nbr FROM so_mstr WHERE so_ship = ? AND so_type = 'BLANKET'";
    String selectSodSql = "SELECT sod_line FROM sod_det WHERE sod_nbr = ? AND sod_item = ? AND sod_po = ? AND sod_status = 'OPEN'";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectSoStmt = con.prepareStatement(selectSoSql)) {

        String order = "";
        selectSoStmt.setString(1, shipto);

        try (ResultSet res = selectSoStmt.executeQuery()) {
            while (res.next()) {
                order = res.getString("so_nbr");
            }
        }

        if (order == null || order.isEmpty()) {
            writeEDILog(control, "ERROR", "No blanket order found for " + shipto);
        } else {
            String line = "";
            try (PreparedStatement selectSodStmt = con.prepareStatement(selectSodSql)) {
                selectSodStmt.setString(1, order);
                selectSodStmt.setString(2, part);
                selectSodStmt.setString(3, po);

                try (ResultSet res = selectSodStmt.executeQuery()) {
                    while (res.next()) {
                        line = res.getString("sod_line");
                    }
                }
            }

            if (line == null || line.isEmpty()) {
                writeEDILog(control, "ERROR", "No open order line found for " + order + "/" + shipto + "/" + part + "/" + po);
            } else {
                myreturn = order + "," + line;
            }
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return myreturn;
}
 
      // JSON return data
    public static String get_edi_idx_JSON(String site, String fromdate, String todate) {
    String x = "";
    String selectSql = "SELECT edx_id, edx_sender, edx_receiver, edx_ts, edx_indoctype, edx_outdoctype, edx_infile, " +
                       "COALESCE(elg_severity, 'success') AS detstatus " +
                       "FROM edi_idx " +
                       "LEFT OUTER JOIN edi_log ON elg_comkey = edx_comkey AND elg_severity = 'error' " +
                       "WHERE edx_site = ? " +
                       "AND edx_ts >= ? " +
                       "AND edx_ts <= ? " +
                       "ORDER BY edx_id DESC";

    try (Connection con = (ds != null) ? ds.getConnection() : DriverManager.getConnection(url + db, user, pass);
         PreparedStatement selectStmt = con.prepareStatement(selectSql)) {

        selectStmt.setString(1, site);
        selectStmt.setTimestamp(2, java.sql.Timestamp.valueOf(fromdate + " 00:00:00"));
        selectStmt.setTimestamp(3, java.sql.Timestamp.valueOf(todate + " 23:59:59"));

        try (ResultSet res = selectStmt.executeQuery()) {
            org.json.simple.JsonArray json = new org.json.simple.JsonArray();
            ResultSetMetaData rsmd = res.getMetaData();
            int numColumns = rsmd.getColumnCount();

            while (res.next()) {
                LinkedHashMap<String, Object> jsonOrderedMap = new LinkedHashMap<>();
                for (int i = 1; i <= numColumns; i++) {
                    String colLabel = rsmd.getColumnLabel(i);
                    String column_name = OVData.ediColumnLabels.get(colLabel);
                    jsonOrderedMap.put(column_name, res.getObject(i));
                }
                json.add(jsonOrderedMap);
            }
            x = json.toJson();
        }
    } catch (Exception e) {
        MainFrame.bslog(e);
    }

    return x;
}

      
    
}
