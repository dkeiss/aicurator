import axios from "axios";
import {API_BASE_URL} from "./ApiConfig";

const API_URL = `${API_BASE_URL}/api/auth`;

class AuthService {

    login(username, password) {
        return axios
            .post(API_URL + "/login", {
                username,
                password
            })
            .then(response => {
                this.setUser(response);
                return response.data;
            });
    }

    logout() {
        localStorage.removeItem("user");
    }

    register(username, email, password) {
        return axios.post(API_URL + "/register", {
            username,
            email,
            password
        });
    }

    setUser(response) {
        if (response.data.accessToken) {
            localStorage.setItem("user", JSON.stringify(response.data));
        }
    }

    getUser() {
        return JSON.parse(localStorage.getItem('user'));
    }

}

export default new AuthService();
